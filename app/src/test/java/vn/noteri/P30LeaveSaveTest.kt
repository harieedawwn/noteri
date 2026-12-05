package vn.noteri

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.feature.editor.SaveQueue
import vn.noteri.feature.pdf.PdfEngines
import vn.noteri.feature.pdf.PdfOpenException
import vn.noteri.feature.pdf.PdfOpener
import vn.noteri.feature.pdf.PdfPageSize
import vn.noteri.feature.pdf.PdfRepository
import vn.noteri.feature.pdf.PdfSource
import vn.noteri.nav.Route
import vn.noteri.nav.openOnce
import vn.noteri.nav.popOwn
import java.io.File
import java.util.Collections
import kotlin.system.measureTimeMillis

/** P30: PDF engine choice and lazy sizes, one editor per open, leaving lands on the origin, ordered saves. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P30LeaveSaveTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var ctx: Context
    private lateinit var root: File
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        root = File(ctx.cacheDir, "p30-test").apply { deleteRecursively(); mkdirs() }
        ctx.deleteDatabase("p30-test.db")
        db = Room.databaseBuilder(ctx, AppDatabase::class.java, "p30-test.db").allowMainThreadQueries().build()
    }
    @After fun tearDown() { db.close(); root.deleteRecursively() }

    private class Counting(val pages: Int) : PdfSource {
        val singles = Collections.synchronizedList(ArrayList<Int>())
        var all = 0
        override val pageCount get() = pages
        override suspend fun pageSizes(): List<PdfPageSize> { all++; return List(pages) { PdfPageSize(100f + it, 200f) } }
        override suspend fun pageSize(index: Int): PdfPageSize { singles += index; return PdfPageSize(100f + index, 200f) }
        override suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int) = Unit
        override fun close() = Unit
    }

    private fun source(): Uri = Uri.fromFile(File(root, "big.pdf").apply { writeBytes(ByteArray(2048) { it.toByte() }) })

    // ---- PDF engines ----

    @Test fun platformEngineWinsAndTheHangingServiceIsNeverAsked() = runBlocking {
        var asked = false
        val fake = Counting(3)
        val ms = measureTimeMillis {
            val s = PdfEngines.open(File("x.pdf"), { fake }, { asked = true; CompletableDeferred<PdfSource>().await() })
            assertTrue(s === fake)
        }
        assertFalse(asked)
        assertTrue("opened in $ms ms", ms < 5_000)
    }

    @Test fun aServiceThatNeverAnswersTimesOutAndReportsTheOriginalError() = runBlocking {
        val never = CompletableDeferred<PdfSource>()
        val ms = measureTimeMillis {
            try {
                PdfEngines.open(File("x.pdf"), { throw PdfOpenException(false) }, { never.await() }, timeoutMs = 300)
                fail("expected PdfOpenException")
            } catch (e: PdfOpenException) { assertFalse(e.passwordProtected) }
        }
        assertTrue("gave up after $ms ms", ms in 250..5_000)
    }

    @Test fun passwordErrorIsFinalAndNeverTriesTheService() = runBlocking {
        var asked = false
        try {
            PdfEngines.open(File("x.pdf"), { throw PdfOpenException(true) }, { asked = true; throw IllegalStateException() })
            fail("expected PdfOpenException")
        } catch (e: PdfOpenException) { assertTrue(e.passwordProtected) }
        assertFalse(asked)
    }

    @Test fun cancellingWhileTheServiceHangsStopsAtOnce() = runBlocking {
        val never = CompletableDeferred<PdfSource>()
        val job = async(Dispatchers.Default) { PdfEngines.open(File("x.pdf"), { throw PdfOpenException(false) }, { never.await() }, timeoutMs = 60_000) }
        delay(100)
        val ms = measureTimeMillis { job.cancel(); withTimeout(2_000) { job.join() } }
        assertTrue(job.isCancelled)
        assertTrue("cancelled in $ms ms", ms < 2_000)
    }

    // ---- import reads one page size ----

    @Test fun importOf300PagesReadsOnlyPageZeroThenLoadPagesFillsTheRest() = runBlocking {
        val fake = Counting(300)
        val repo = PdfRepository(ctx, db, DocFiles(root), PdfOpener { fake }, clock = { 1L }, newId = { "big" })
        val doc = repo.import(source(), null)
        assertEquals(300, doc.pageCount)
        assertEquals(listOf(0), fake.singles.toList())
        assertEquals(0, fake.all)
        // Opening the editor reads the other sizes once and stores them.
        val pages = repo.loadPages("big")
        assertEquals(300, pages.size)
        assertEquals(100f, pages[0].widthPt, 0f)
        assertEquals(399f, pages[299].widthPt, 0f)
        val reads = fake.singles.size
        assertEquals(300, reads)
        repo.loadPages("big")
        assertEquals("sizes are stored, not read again", reads, fake.singles.size)
        // The library cover needs page 0 only.
        fake.singles.clear()
        repo.renderCover("big", 120)
        assertEquals(listOf(0), fake.singles.toList())
        assertEquals(0, fake.all)
    }

    // ---- navigation ----

    @Composable private fun Graph(out: Array<NavHostController?>) {
        val nav = rememberNavController()
        out[0] = nav
        NavHost(nav, startDestination = Route.Home) {
            composable<Route.Home> { Text("home") }
            composable<Route.FolderView> { Text("folder") }
            composable<Route.Editor> { Text("editor") }
        }
    }

    private fun editors(nav: NavHostController) = nav.currentBackStack.value.count { it.destination.route?.contains("Editor") == true }

    @Test fun twoQuickOpensPushOneEditorAndBackLandsOnTheOrigin() {
        val holder = arrayOfNulls<NavHostController>(1)
        rule.setContent { Graph(holder) }
        rule.waitForIdle()
        val nav = holder[0]!!
        rule.runOnUiThread {
            nav.openOnce(Route.FolderView("f"))
        }
        rule.waitForIdle()
        var second = true
        rule.runOnUiThread {
            nav.openOnce(Route.Editor("doc1"))
            second = nav.openOnce(Route.Editor("doc1"))      // same frame: the screen on top is still moving
        }
        rule.waitForIdle()
        assertFalse(second)
        assertEquals(1, editors(nav))
        // Even a deep link that skips the settled check cannot stack a copy of the same route.
        rule.runOnUiThread { nav.navigate(Route.Editor("doc1")) { launchSingleTop = true } }
        rule.waitForIdle()
        assertEquals(1, editors(nav))
        val entry = nav.currentBackStackEntry!!
        rule.runOnUiThread { assertTrue(nav.popOwn(entry)); assertFalse("already leaving: second pop ignored", nav.popOwn(entry)) }
        rule.waitForIdle()
        assertTrue(nav.currentBackStackEntry!!.destination.route!!.contains("FolderView"))
    }

    // ---- save order ----

    @Test fun anOlderSlowWriteNeverLandsAfterANewerOne() = runBlocking {
        val q = SaveQueue()
        val written = Collections.synchronizedList(ArrayList<Int>())
        val gate = CompletableDeferred<Unit>()
        val a = launch(Dispatchers.Default, start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { q.run { gate.await(); delay(50); written += 1 } }
        val b = launch(Dispatchers.Default, start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { q.run { written += 2 } }
        val c = launch(Dispatchers.Default, start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { q.run { written += 3 } }
        delay(50)
        gate.complete(Unit)
        withTimeout(5_000) { a.join(); b.join(); c.join() }
        assertEquals(listOf(1, 2, 3), written.toList())
    }
}
