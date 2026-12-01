package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.undo.AddPage
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.pdf.BytesLru
import vn.noteri.feature.pdf.PageGeom
import vn.noteri.feature.pdf.PdfBackdrop
import vn.noteri.feature.pdf.PdfOpenException
import vn.noteri.feature.pdf.PdfPageSize
import vn.noteri.feature.pdf.PdfSource
import vn.noteri.feature.pdf.TileMath
import vn.noteri.feature.pdf.TileScheduler
import java.util.Collections

/** pdf.md: tile math, byte-bounded LRU, job cancellation, a 300-page PDF that lays out without rendering it all. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class PdfLogicTest {

    // ---- tile math ----

    @Test fun bucketsRoundUpAndStopAtFourX() {
        assertEquals(0, TileMath.bucketFor(1f))
        assertEquals(1, TileMath.bucketFor(1.2f))
        assertEquals(2, TileMath.bucketFor(2f))
        assertEquals(3, TileMath.bucketFor(2.01f))
        assertEquals(4, TileMath.bucketFor(9f))
        assertFalse(TileMath.needsTiles(1.0f))
        assertTrue(TileMath.needsTiles(1.5f))
    }

    @Test fun visibleTilesCoverTheViewportOnly() {
        val out = IntArray(4)
        // 1080 x 1527 px page: 3 columns (512, 512, 56) x 3 rows.
        assertEquals(3, TileMath.cols(1080)); assertEquals(3, TileMath.rows(1527))
        assertTrue(TileMath.visibleTiles(1080, 1527, 0f, 0f, 1080f, 1527f, out))
        assertEquals(listOf(0, 0, 2, 2), out.toList())
        // A viewport inside the middle tile touches exactly one tile.
        assertTrue(TileMath.visibleTiles(1080, 1527, 600f, 600f, 900f, 900f, out))
        assertEquals(listOf(1, 1, 1, 1), out.toList())
        // Exactly on a tile border: the right edge at 512 belongs to tile 0 only.
        assertTrue(TileMath.visibleTiles(1080, 1527, 10f, 10f, 512f, 512f, out))
        assertEquals(listOf(0, 0, 0, 0), out.toList())
        // Partly outside the page is clamped; fully outside is empty.
        assertTrue(TileMath.visibleTiles(1080, 1527, -300f, -300f, 100f, 100f, out))
        assertEquals(listOf(0, 0, 0, 0), out.toList())
        assertFalse(TileMath.visibleTiles(1080, 1527, 1100f, 0f, 1300f, 100f, out))
        assertFalse(TileMath.visibleTiles(1080, 1527, 0f, -50f, 100f, 0f, out))
    }

    @Test fun edgeTilesAreSmaller() {
        val r = IntArray(4)
        TileMath.tileRect(2, 2, 1080, 1527, r)
        assertEquals(listOf(1024, 1024, 56, 503), r.toList())
        TileMath.tileRect(0, 0, 300, 200, r)
        assertEquals(listOf(0, 0, 300, 200), r.toList())
    }

    @Test fun tileKeysAreUnique() {
        val keys = HashSet<Long>()
        for (src in 0 until 300 step 7) for (b in 0..4) for (tx in 0..9) for (ty in 0..9) keys += TileMath.key(src, b, tx, ty)
        keys += TileMath.key(5, TileMath.LOW, 1080, 0)
        assertEquals(43 * 5 * 100 + 1, keys.size)
    }

    @Test fun tallPagesGetAnarrowerLowResBitmap() {
        val normal = TileMath.lowResWidth(1080f, 595f, 842f, 6_000_000)
        assertEquals(1080, normal)
        val tall = TileMath.lowResWidth(1080f, 595f, 14_000f, 6_000_000)
        assertTrue(tall < 1080)
        assertTrue(tall * (tall * 14_000f / 595f) <= 6_000_000f * 1.02f)
    }

    // ---- LRU by bytes ----

    @Test fun lruEvictsByBytesLeastRecentFirst() {
        val evicted = ArrayList<String>()
        val lru = BytesLru<String, Int>(100, { it }) { k, _ -> evicted += k }
        lru.put("a", 40); lru.put("b", 40)
        lru.get("a")                    // a is now newer than b
        lru.put("c", 40)                // 120 > 100 -> b goes
        assertEquals(listOf("b"), evicted)
        assertEquals(80L, lru.bytes)
        assertTrue(lru.contains("a") && lru.contains("c") && !lru.contains("b"))
        lru.put("d", 90)                // evicts a and c, keeps the newest
        assertEquals(listOf("b", "a", "c"), evicted)
        assertEquals(90L, lru.bytes)
        lru.put("big", 500)             // a single oversize entry stays alone
        assertEquals(1, lru.size); assertEquals(500L, lru.bytes)
    }

    @Test fun lruReplacingAKeyKeepsTheByteCountHonest() {
        val lru = BytesLru<String, Int>(1000, { it })
        lru.put("a", 300); lru.put("a", 100)
        assertEquals(100L, lru.bytes)
        lru.remove("a"); assertEquals(0L, lru.bytes)
        lru.put("x", 5); lru.put("y", 6); lru.clear()
        assertEquals(0L, lru.bytes); assertEquals(0, lru.size)
    }

    @Test fun backdropBudgetFollowsTheHeapClass() {
        assertEquals(32L * 1024 * 1024, PdfBackdrop.budgetBytes(96))
        assertEquals(64L * 1024 * 1024, PdfBackdrop.budgetBytes(384))
    }

    // ---- job cancellation ----

    @Test fun schedulerCancelsJobsThatLeftTheWishList() = runBlocking {
        val gates = HashMap<Int, CompletableDeferred<Unit>>()
        val cancelled = Collections.synchronizedList(ArrayList<Int>())
        val done = HashSet<Int>()
        val s = TileScheduler<Int>(this, 2, { it in done }) { k ->
            val g = CompletableDeferred<Unit>().also { gates[k] = it }
            try { g.await(); done += k } catch (e: kotlinx.coroutines.CancellationException) { cancelled += k; throw e }
        }
        s.want(listOf(1, 2, 3, 4))
        yield()
        assertEquals(2, s.runningCount)            // only two at a time, in priority order
        assertTrue(s.isRunning(1) && s.isRunning(2) && !s.isRunning(3))
        s.want(listOf(2, 9))                       // 1 scrolled away, 9 is new
        yield()
        assertEquals(listOf(1), cancelled)
        assertTrue(s.isRunning(2) && s.isRunning(9))
        gates[2]!!.complete(Unit); yield(); yield()
        assertTrue(2 in done); assertFalse(s.isRunning(2))
        s.cancelAll(); yield()
        assertEquals(0, s.runningCount)
        assertEquals(listOf(1, 9), cancelled.sorted())
    }

    // ---- 300 pages ----

    private class FakePdf(val pages: Int, val gate: CompletableDeferred<Unit>? = null) : PdfSource {
        val rendered = Collections.synchronizedList(ArrayList<Int>())
        val cancelledInFlight = Collections.synchronizedList(ArrayList<Int>())
        var closed = false
        override val pageCount get() = pages
        override suspend fun pageSizes() = List(pages) { PdfPageSize(595f, 842f) }
        override suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int) {
            try { gate?.await() } catch (e: kotlinx.coroutines.CancellationException) { cancelledInFlight += page; throw e }
            Canvas(out).drawText("$page", 10f, 20f, Paint())
            rendered += page
        }
        override fun close() { closed = true }
    }

    private fun geoms(n: Int) = List(n) { PageGeom(595f, 842f, it) }

    @Test fun threeHundredPagesLayOutWithoutRenderingThemAll() = runBlocking {
        val doc = InkDocument(List(300) { PageInk() }, geoms(300))
        assertEquals(300, doc.pageCount)
        val layout = PageLayout(Paper(), 300).also { it.setCount(300, doc.worldHeights(595f)) }
        assertTrue(layout.totalHeight > 300 * 842f)
        val pdf = FakePdf(300)
        val b = PdfBackdrop(pdf, doc.geom!!, this, null, 64L * 1024 * 1024)
        val range = IntArray(2)
        // Scrolled to the middle of the book: look at pages 150..151.
        val y0 = layout.top(150) + 10f; val y1 = layout.top(151) + 400f
        layout.visibleRange(y0, y1, range)
        b.update(layout, range[0], range[1], 0f, y0, 595f, y1, 1.8f, 1.8f)
        repeat(60) { yield() }
        assertTrue("rendered ${pdf.rendered}", pdf.rendered.size <= 2 + 2 * PdfBackdrop.PREFETCH_PAGES)
        assertTrue(pdf.rendered.all { it in 148..153 })
        assertTrue(150 in pdf.rendered && 151 in pdf.rendered)
        assertTrue(b.cachedBytes > 0)
        // Same view again: nothing new to render.
        val before = pdf.rendered.size
        b.update(layout, range[0], range[1], 0f, y0, 595f, y1, 1.8f, 1.8f)
        repeat(20) { yield() }
        assertEquals(before, pdf.rendered.size)
        b.close(); assertTrue(pdf.closed)
    }

    @Test fun zoomingInRendersOnlyTheTilesOnScreen() = runBlocking {
        val doc = InkDocument(List(10) { PageInk() }, geoms(10))
        val layout = PageLayout(Paper(), 10).also { it.setCount(10, doc.worldHeights(595f)) }
        val pdf = FakePdf(10)
        val b = PdfBackdrop(pdf, doc.geom!!, this, null, 64L * 1024 * 1024)
        // 3x zoom into the top-left corner of page 0: a 150 x 200 pt window.
        b.update(layout, 0, 0, 0f, 0f, 150f, 200f, 5.4f, 1.8f)
        repeat(80) { yield() }
        // One low-res page + the tiles under the window; far fewer than the 12+ tiles of the whole page at 3x.
        assertTrue("rendered ${pdf.rendered.size}", pdf.rendered.size in 2..12)
        b.close()
    }

    @Test fun backdropCancelsRendersThatScrolledOut() = runBlocking {
        val doc = InkDocument(List(300) { PageInk() }, geoms(300))
        val layout = PageLayout(Paper(), 300).also { it.setCount(300, doc.worldHeights(595f)) }
        val gate = CompletableDeferred<Unit>()
        val pdf = FakePdf(300, gate)
        val b = PdfBackdrop(pdf, doc.geom!!, this, null, 64L * 1024 * 1024)
        b.update(layout, 0, 0, 0f, 0f, 595f, 800f, 1.8f, 1.8f)
        yield(); yield()
        assertEquals(PdfBackdrop.MAX_JOBS, b.runningJobs)
        // Fling to page 200: the jobs for pages 0..2 are cancelled while still waiting for the renderer.
        val y = layout.top(200)
        b.update(layout, 200, 200, 0f, y, 595f, y + 800f, 1.8f, 1.8f)
        yield(); yield()
        assertTrue("cancelled ${pdf.cancelledInFlight}", pdf.cancelledInFlight.isNotEmpty())
        assertTrue(pdf.cancelledInFlight.all { it <= 2 })
        assertTrue(pdf.rendered.isEmpty())
        b.close()
    }

    // ---- inserting blank pages in a PDF document ----

    @Test fun blankPagesKeepGeometryThroughUndo() {
        val doc = InkDocument(List(2) { PageInk() }, listOf(PageGeom(612f, 792f, 0), PageGeom(595f, 842f, 1)))
        val undo = UndoStack(doc)
        undo.push(AddPage(1))                       // "Thêm trang trống" after page 0
        assertEquals(listOf(0, -1, 1), doc.geom!!.map { it.src })
        assertEquals(612f, doc.geom!![1].widthPt, 0f)  // same size as the page before it
        undo.push(DeletePage(0))
        assertEquals(listOf(-1, 1), doc.geom!!.map { it.src })
        undo.undo()
        assertEquals(listOf(0, -1, 1), doc.geom!!.map { it.src })
        undo.undo()
        assertEquals(listOf(0, 1), doc.geom!!.map { it.src })
        assertEquals(2, doc.pageCount)
        val heights = doc.worldHeights(595f)!!
        assertEquals(595f * 792f / 612f, heights[0], 0.01f)
    }

    @Test fun geometryRoundTripsThroughRoomBackgrounds() {
        val g = listOf(PageGeom(612f, 792f, 3), PageGeom(612f, 792f, -1))
        val back = g.mapIndexed { i, p -> PageGeom.fromBackground(p.widthPt, p.heightPt, p.background(), i) }
        assertEquals(g, back)
        assertEquals(595f * PageGeom.A4_RATIO, PageGeom(0f, 0f, 0).worldHeight(595f), 0.01f)
    }

    @Test fun openFailuresCarryTheReason() {
        assertTrue(PdfOpenException(passwordProtected = true).passwordProtected)
        assertNull(PdfOpenException(false).cause)
    }
}
