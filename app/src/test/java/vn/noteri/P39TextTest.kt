package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableStringBuilder
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.backup.RestoreMode
import vn.noteri.feature.recognize.RecognitionIndexer
import vn.noteri.feature.recognize.Recognizer
import vn.noteri.feature.text.MdEditText
import vn.noteri.feature.text.MdLook
import vn.noteri.feature.text.MdStyle
import vn.noteri.feature.text.MdStyler
import vn.noteri.feature.text.NotTextException
import vn.noteri.feature.text.TextHistory
import vn.noteri.feature.text.TextPatches
import vn.noteri.feature.text.TextPdf
import vn.noteri.feature.text.TextStore
import java.io.File

/** P39, the Android half: the live editor, storage, search, backup and PDF pages of text documents. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class P39TextTest {
    private val ctx: android.content.Context = ApplicationProvider.getApplicationContext()
    private val made = ArrayList<BackupHarness>()
    private fun device(name: String) = BackupHarness(name).also { made += it }
    @After fun tearDown() = made.forEach { it.close() }

    private val look = MdLook(0xFF000000.toInt(), 0xFF888888.toInt(), 0xFF0000FF.toInt(), 0x330000FF, 0xFFEEEEEE.toInt(), Typeface.DEFAULT, Typeface.DEFAULT_BOLD, Typeface.MONOSPACE, 40)

    private fun editor(text: String, h: TextHistory = TextHistory()) = MdEditText(ctx, h).apply {
        styler = MdStyler(look)
        layoutParams = android.view.ViewGroup.LayoutParams(-1, -2)
        open(SpannableStringBuilder(text).also { MdStyler(look).all(it) })
        measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); layout(0, 0, measuredWidth, measuredHeight)
    }

    private fun MdEditText.look(): List<String> = text!!.getSpans(0, length(), MdStyle::class.java).map { "${text!!.getSpanStart(it)}-${text!!.getSpanEnd(it)}" }.sorted()

    @Test fun oneKeyInALongTextRestylesOnlyItsParagraph() {
        val para = "- Ý **quan trọng** số một nói về ==đạo hàm== của hàm số"
        val long = generateSequence(0) { it + 1 }.map { "$para $it" }.takeWhile { it.isNotEmpty() }.take(50_000 / 58 + 1).joinToString("\n")
        assertTrue(long.length >= 50_000)
        val e = editor(long)
        val at = long.length / 2; val from = TextPatches.lineStart(long, at); val to = TextPatches.lineEnd(long, at)
        val others = e.text!!.getSpans(0, e.length(), MdStyle::class.java).filter { s -> e.text!!.getSpanEnd(s) < from || e.text!!.getSpanStart(s) > to }
        val ms = List(20) { val t = System.nanoTime(); e.text!!.insert(at + it, "x"); assertEquals(from..to + it + 1, e.styled); (System.nanoTime() - t) / 1_000_000.0 }
        println("P39 50k typing: median key ${ms.sorted()[10]} ms, all $ms")
        // 590 ms before MdBuffer kept shifted spans away from the layout, about 7 ms with it (JVM).
        assertTrue("a key takes ${ms.sorted()[10]} ms", ms.sorted()[10] < 150)
        val after = e.text!!.getSpans(0, e.length(), MdStyle::class.java).toHashSet()
        assertTrue("spans of every other paragraph are the same objects", others.isNotEmpty() && others.all { it in after })
    }

    @Test fun incrementalStylingEqualsStylingFromScratch() {
        val e = editor("# Tựa\nmột **hai** ba\n- [ ] việc\n```\n# code\n```\n==cuối==")
        fun check(what: String) {
            val fresh = editor(e.text.toString())
            assertEquals(what, fresh.look(), e.look())
            assertEquals("$what: laid out like a fresh text", List(fresh.layout.lineCount) { fresh.layout.getLineTop(it) to fresh.layout.getLineEnd(it) }, List(e.layout.lineCount) { e.layout.getLineTop(it) to e.layout.getLineEnd(it) })
        }
        e.text!!.insert(10, "\n"); check("split a line inside a bold word")
        e.text!!.delete(10, 11); check("join it again")
        val fence = e.text!!.indexOf("```"); e.text!!.delete(fence, fence + 1); check("a fence broken: everything below changes")
        e.text!!.insert(fence, "`"); check("and mended"); e.text!!.replace(0, e.length(), "> x\n*y*"); check("everything replaced")
    }

    @Test fun typingEnterAndUndoInTheEditor() {
        val h = TextHistory(); val e = editor("", h); var edits = 0; e.onEdited = { edits++ }
        for (c in "- một") e.text!!.append(c)
        e.setSelection(e.length()); e.text!!.append("\n")
        assertEquals("- một\n- ", e.text.toString()); assertEquals(e.length(), e.selectionStart)
        e.text!!.append("\n"); assertEquals("- một\n", e.text.toString().trimEnd('\n') + "\n")
        e.undo(); e.undo(); assertEquals("Enter and its marker go together", "- một", e.text.toString())
        e.redo(); assertEquals("- một\n- ", e.text.toString())
        e.setSelection(2, 5); e.apply(TextPatches.wrap(e.text!!, 2, 5, "==")); assertEquals("- ==một==\n- ", e.text.toString())
        e.undo(); assertEquals("- một\n- ", e.text.toString()); assertTrue(edits > 5)
    }

    private fun store(d: BackupHarness) = TextStore(d.db, d.files, d.repo)

    @Test fun textDocsSurviveBackupAndRestoreAndStayFindable() = runBlocking {
        val a = device("p39a"); val body = "# Định luật\nLực ==hấp dẫn== rất nhỏ"
        val doc = store(a).create("Vật lí", body, null)
        val b = device("p39b"); val zip = a.exportBytes()
        b.service.restore(b.service.prepare(zip.inputStream()), RestoreMode.Replace)
        assertArrayEquals(zip, b.exportBytes())
        val back = b.db.docs().observeAll().first().single()
        assertEquals(DocKind.TEXT.name, back.kind); assertEquals(body, store(b).read(back.id))
        assertEquals("the restored text is found by content", listOf(doc.id), store(b).search("hap dan").map { it.docId })
        // Added next to itself: a second copy with its own text.
        b.service.restore(b.service.prepare(zip.inputStream()), RestoreMode.Add)
        assertEquals(2, store(b).search("lực").size)
        val copy = a.repo.duplicate(doc.id)!!
        assertEquals(body, store(a).read(copy.id))
        store(a).write(copy.id, "khác hẳn"); assertEquals(body, store(a).read(doc.id))
    }

    @Test fun backupsFromBeforeTextDocsStillOpen() = runBlocking {
        val a = device("p39c")
        val manifest = """{"app":"noteri-android","fmt":2,"appVersion":"2.0.90","createdAt":1,"scope":"all","folders":[],"docs":[{"id":"n1","folderId":null,"kind":"NOTEBOOK","title":"Cũ","paperStyle":"BLANK","paperSize":"A4","paperColor":0,"pageCount":1,"lastPage":0,"sort":0,"createdAt":0,"updatedAt":0,"openedAt":0}],"pages":[]}"""
        val zip = java.io.ByteArrayOutputStream().also { o -> java.util.zip.ZipOutputStream(o).use { it.putNextEntry(java.util.zip.ZipEntry("manifest.json")); it.write(manifest.toByteArray()); it.closeEntry() } }.toByteArray()
        a.service.restore(a.service.prepare(zip.inputStream()), RestoreMode.Replace)
        assertEquals("Cũ", a.db.docs().observeAll().first().single().title)
    }

    private object NoReader : Recognizer {
        override suspend fun modelReady() = true
        override suspend fun downloadModel() = true
        override suspend fun recognizeLine(strokes: List<vn.noteri.core.model.InkStroke>, width: Float, height: Float) = ""
    }

    @Test fun searchFollowsEditsAndHandwritingLeavesItAlone() = runBlocking {
        val d = device("p39d"); val s = store(d)
        val t = s.create("A", "chữ **đ**ậm nửa từ", null)
        assertEquals(1, s.search("đậm").size); assertEquals(0, s.search("tích phân").size)
        s.write(t.id, "bây giờ là tích phân"); s.file(t.id).setLastModified(12345000)
        assertEquals(1, s.search("tich phan").size); assertEquals(0, s.search("đậm").size)
        RecognitionIndexer(d.db, PageStore(d.files), d.repo, NoReader).run()
        assertEquals("the handwriting pass keeps typed text", 1, d.db.pageText().stamps().size)
        d.db.pageText().clear(); assertEquals("switching handwriting off is repaired", 1, s.search("phân").size)
        s.write(t.id, List(9000) { "dòng thứ $it" }.joinToString("\n") + "\nkết thúc xa"); assertEquals(1, s.search("kết thúc").size)
        d.repo.trashDoc(t.id); assertEquals(0, s.search("phân").size)
    }

    @Test fun importCopiesAndRefusesWhatIsNotText() = runBlocking {
        val d = device("p39e"); val s = store(d)
        fun uri(name: String, b: ByteArray) = Uri.parse("content://x/$name").also { u -> shadowOf(ctx.contentResolver).registerInputStreamSupplier(u) { b.inputStream() } }
        val doc = s.import(ctx.contentResolver, uri("Bài 1.md", "# Chào\r\nbạn".toByteArray()), null)
        assertEquals("Bài 1" to "# Chào\nbạn", d.repo.getDoc(doc.id)!!.title to s.read(doc.id))
        val n = d.db.docs().live().size
        assertTrue(runCatching { s.import(ctx.contentResolver, uri("a.md", byteArrayOf(1, 0, 0, 0, 2, 0, 0)), null) }.exceptionOrNull() is NotTextException)
        assertTrue(runCatching { s.import(ctx.contentResolver, uri("b.txt", ByteArray(TextStore.MAX_BYTES + 1) { 65 }), null) }.isFailure)
        assertEquals("a refused file leaves no document", n, d.db.docs().live().size)
        assertEquals("Chào", TextStore.titleOf("\n# **Chào**\nbạn"))
        File(s.file(doc.id).path + ".tmp").let { assertTrue("no half-written file stays", !it.exists()) }
        d.repo.createDoc(DocKind.TEXT, "", Paper()).let { assertEquals("", s.read(it.id)) }
    }

    @Test fun pdfPagesHoldEveryLine() {
        val src = "# Tựa\n" + List(120) { "Dòng $it **đậm** ==che==" }.joinToString("\n") + "\n" + "rất dài ".repeat(1500)
        val pdf = TextPdf(look).layout(src)
        assertTrue("${pdf.pageCount} pages", pdf.pageCount in 5..9)
        for (p in 0 until pdf.pageCount) {
            val b = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
            pdf.draw(Canvas(b), p)
            fun ink(y0: Int, y1: Int) = (y0 until y1).any { y -> (0 until 595).any { x -> b.getPixel(x, y) != -1 } }
            assertTrue("text on page $p", ink(56, 300)); assertTrue("page number on $p", ink(795, 820)); assertTrue("margins free on $p", !ink(0, 50) && !ink(785, 795))
        }
    }
}
