package vn.noteri

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.model.DocKind
import vn.noteri.feature.pdf.PdfImportController
import vn.noteri.feature.pdf.PdfImportUi
import vn.noteri.feature.pdf.PdfOpenException
import vn.noteri.feature.pdf.PdfOpener
import vn.noteri.feature.pdf.PdfPageSize
import vn.noteri.feature.pdf.PdfRepository
import vn.noteri.feature.pdf.PdfSource
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/** Import: copy, page sizes into Room, errors for broken/password PDFs, cancel removes the partial copy. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PdfImportTest {
    private lateinit var ctx: Context
    private lateinit var root: File
    private lateinit var db: AppDatabase
    private lateinit var files: DocFiles

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        root = File(ctx.cacheDir, "pdf-test").apply { deleteRecursively(); mkdirs() }
        ctx.deleteDatabase("pdf-test.db")
        db = Room.databaseBuilder(ctx, AppDatabase::class.java, "pdf-test.db").allowMainThreadQueries().build()
        files = DocFiles(root)
    }
    @After fun tearDown() { db.close(); root.deleteRecursively() }

    private class Fake(val sizes: List<PdfPageSize>) : PdfSource {
        override val pageCount get() = sizes.size
        override suspend fun pageSizes() = sizes
        override suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int) = Unit
        override fun close() = Unit
    }

    private fun repo(opener: PdfOpener) = PdfRepository(ctx, db, files, opener, clock = { 5_000L }, newId = { "pdf1" })

    private fun source(bytes: Int = 4096, name: String = "Giáo trình Xác suất — Chương 3.pdf"): Uri {
        val f = File(root, name).apply { writeBytes(ByteArray(bytes) { (it % 251).toByte() }) }
        return Uri.fromFile(f)
    }

    @Test fun importCopiesFileAndStoresPageSizes() = runBlocking {
        val sizes = listOf(PdfPageSize(612f, 792f), PdfPageSize(842f, 595f), PdfPageSize(595f, 842f))
        val r = repo { Fake(sizes) }
        val progress = ArrayList<Float>()
        val doc = r.import(source(200_000), "folder1") { progress += it }
        assertEquals(DocKind.PDF, doc.kind)
        assertEquals("Giáo trình Xác suất — Chương 3", doc.title)
        assertEquals(3, doc.pageCount)
        assertEquals("folder1", doc.folderId)
        assertEquals(200_000L, r.sourceFile("pdf1").length())
        assertFalse(File(files.dir("pdf1"), "source.pdf.tmp").exists())
        assertTrue(progress.isNotEmpty() && progress.last() == 1f && progress.zipWithNext().all { (a, b) -> b >= a })
        val pages = r.loadPages("pdf1")
        assertEquals(listOf(0, 1, 2), pages.map { it.src })
        assertEquals(842f, pages[1].widthPt, 0f)                  // landscape page keeps its own size
        assertEquals(1, db.docs().observeAll().first().size)
        assertTrue(files.readMeta("pdf1")?.kind == "PDF")
        // Blank pages inserted later survive a save/load round trip.
        r.savePages("pdf1", pages.take(1) + pages[0].copy(src = -1) + pages.drop(1))
        assertEquals(listOf(0, -1, 1, 2), r.loadPages("pdf1").map { it.src })
    }

    @Test fun brokenPdfLeavesNothingBehind() = runBlocking {
        val r = repo { throw PdfOpenException(passwordProtected = false) }
        try { r.import(source(), null); fail("expected PdfOpenException") } catch (e: PdfOpenException) { assertFalse(e.passwordProtected) }
        assertFalse(files.dir("pdf1").exists())
        assertTrue(db.docs().observeAll().first().isEmpty())
    }

    @Test fun cancelStopsCopyingAndRemovesThePartialFile() = runBlocking {
        val r = repo { Fake(listOf(PdfPageSize(595f, 842f))) }
        val uri = source(4 * 1024 * 1024)
        val ref = java.util.concurrent.atomic.AtomicReference<Job>()
        val job = async(Dispatchers.IO, start = kotlinx.coroutines.CoroutineStart.LAZY) { r.import(uri, null) { p -> if (p > 0.2f) ref.get().cancel() } }
        ref.set(job)
        job.start()
        try { job.await(); fail("expected cancellation") } catch (e: CancellationException) { /* expected */ }
        assertFalse(files.dir("pdf1").exists())
        assertTrue(db.docs().observeAll().first().isEmpty())
    }

    @Test fun controllerShowsTheErrorSheetForPasswordProtectedFiles() = runBlocking {
        val r = repo { throw PdfOpenException(passwordProtected = true) }
        val opened = ArrayList<String>()
        val c = PdfImportController(r, CoroutineScope(Dispatchers.IO), { opened += it }, {})
        c.start(source())
        withTimeout(10_000) { while (c.ui != PdfImportUi.Failed) kotlinx.coroutines.delay(10) }
        assertTrue(opened.isEmpty())
        c.dismiss()
        assertEquals(PdfImportUi.Idle, c.ui)
        // A good file afterwards opens the editor and clears the sheet.
        val good = PdfImportController(repo { Fake(listOf(PdfPageSize(595f, 842f))) }, CoroutineScope(Dispatchers.IO), { opened += it }, {})
        good.start(source())
        withTimeout(10_000) { while (opened.isEmpty()) kotlinx.coroutines.delay(10) }
        assertEquals(listOf("pdf1"), opened)
    }
}
