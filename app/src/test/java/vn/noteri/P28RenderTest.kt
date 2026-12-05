package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.canvas.InkSurfaceView
import vn.noteri.feature.editor.canvas.PageFrame
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.canvas.PageSource
import vn.noteri.feature.editor.canvas.RenderCache
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.SurfaceEraser
import vn.noteri.feature.editor.canvas.TileLayers
import vn.noteri.feature.editor.canvas.ViewState
import vn.noteri.feature.editor.canvas.ViewTransform
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.undo.Command
import java.lang.management.ManagementFactory
import kotlin.random.Random

/** P28: tiled dry-ink cache (same pixels, cost per stroke independent of zoom), eraser commits on UP only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class P28RenderTest {
    private val w = 595f
    private val h = 842f
    private val paper = Paper(style = PaperStyle.DOTS)

    private class Source(override val paper: Paper, val list: MutableList<InkStroke>, val objs: List<PageObject> = emptyList()) : PageSource {
        override fun strokes(page: Int) = list
        override fun objects(page: Int) = objs
        override val mainContext = ObjectContext.None
        override val workerContext = ObjectContext.None
    }

    private fun stroke(id: Long, x: Float, y: Float, len: Float, tool: InkTool = InkTool.PEN, rnd: Random = Random(id)): InkStroke {
        val n = 24
        val pts = FloatArray(n * InkStroke.STRIDE)
        for (i in 0 until n) {
            val o = i * InkStroke.STRIDE
            pts[o] = x + len * i / n; pts[o + 1] = y + 6f * kotlin.math.sin(i * 0.7f) + rnd.nextFloat()
            pts[o + 2] = i * 8f; pts[o + 3] = 0.5f; pts[o + 4] = -1f; pts[o + 5] = -1f
        }
        val argb = if (tool == InkTool.HIGHLIGHTER) 0xFFFFD54F.toInt() else 0xFF1E2433.toInt()
        return InkStroke(id, tool, argb, if (tool == InkTool.HIGHLIGHTER) 14f else 2.5f, pts)
    }

    private fun cache(budget: Long = Long.MAX_VALUE) =
        TileLayers(CoroutineScope(Dispatchers.Unconfined), budget, {}, Dispatchers.Unconfined)

    private fun frame(src: PageSource, version: Int, scale: Float, fit: Float, vx0: Float = 0f, vy0: Float = 0f, vx1: Float = w, vy1: Float = h) =
        PageFrame().apply {
            source = src; page = 0; this.version = version; this.w = this@P28RenderTest.w; this.h = this@P28RenderTest.h
            l = -vx0 * scale; t = -vy0 * scale; r = l + this.w * scale; b = t + this.h * scale
            this.scale = scale; this.fit = fit; settled = true; light = true
            visible.set(vx0, vy0, vx1, vy1)
            toScreen.setScale(scale, scale); toScreen.postTranslate(l, t)
        }

    private val screen = Canvas(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888))

    @Test fun tilesHaveThePixelsOfTheWholePageBitmap() {
        val rnd = Random(28)
        val strokes = MutableList(80) { i ->
            stroke(i + 1L, rnd.nextFloat() * 500f, rnd.nextFloat() * 800f, 40f + rnd.nextFloat() * 300f,
                if (i % 7 == 0) InkTool.HIGHLIGHTER else InkTool.PEN, rnd)
        }
        val objects = listOf(ShapeObj(900, ShapeKind.RECT, Frame(120f, 200f, 260f, 180f), 0xFF3366CC.toInt(), fillArgb = 0x553366CC))
        val src = Source(paper, strokes, objects)
        val fit = 0.5f
        for (k in intArrayOf(1, 3, 6)) {
            val c = cache()
            c.draw(screen, frame(src, 1, fit * k, fit))
            val whole = PageRenderer().renderBitmap(paper, w, h, strokes, (w * fit * k).toInt(), true, objects, ObjectContext.None, true)
            var diff = 0L; var total = 0L
            for (t in c.tilesOf(0)) {
                val bmp = t.bmp!!
                assertTrue("tile ≤ 512 px", bmp.width <= RenderCache.TILE && bmp.height <= RenderCache.TILE)
                val a = IntArray(t.w * t.h); val b = IntArray(t.w * t.h)
                bmp.getPixels(a, 0, t.w, 0, 0, t.w, t.h)
                whole.getPixels(b, 0, t.w, t.x, t.y, t.w, t.h)
                for (i in a.indices) if (a[i] != b[i]) diff++
                total += a.size
            }
            assertEquals("tiles cover the page at ${k}x", whole.width.toLong() * whole.height, total)
            assertTrue("pixel diff at ${k}x = $diff of $total", diff <= total / 100)
        }
    }

    @Test fun appendCostsOnlyItsTilesAtEveryZoom() {
        val fit = 1.75f
        val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val tid = Thread.currentThread().id
        val perZoom = ArrayList<Double>()
        for (k in intArrayOf(1, 3, 6)) {
            val s = fit * k
            val list = ArrayList<InkStroke>()
            val src = Source(paper, list)
            val c = cache()
            val vx0 = 40f; val vy0 = 60f; val vx1 = minOf(vx0 + 1080f / s, w - 20f); val vy1 = minOf(vy0 + 1800f / s, h - 20f)
            c.draw(screen, frame(src, 0, s, fit, vx0, vy0, vx1, vy1))
            val renders0 = c.renders
            val rnd = Random(k)
            var tiles = 0; var ns = 0L; var bytes = 0L
            for (i in 1..200) {
                val st = stroke(i.toLong(), vx0 + rnd.nextFloat() * (vx1 - vx0 - 30f), vy0 + rnd.nextFloat() * (vy1 - vy0), 25f, rnd = rnd)
                list += st
                val a0 = c.appends; val t0 = System.nanoTime(); val b0 = bean.getThreadAllocatedBytes(tid)
                assertTrue(c.append(0, i - 1, i, st, w, h, true))
                ns += System.nanoTime() - t0; bytes += bean.getThreadAllocatedBytes(tid) - b0
                val touched = c.appends - a0
                assertTrue("stroke $i at ${k}x touched $touched tiles", touched in 1..4)
                tiles += touched
                if (i % 20 == 0) c.draw(screen, frame(src, i, s, fit, vx0, vy0, vx1, vy1))
            }
            assertEquals("no tile was re-rendered at ${k}x", renders0, c.renders)
            assertTrue("no whole-page bitmap at ${k}x", c.largestPixels <= RenderCache.TILE * RenderCache.TILE)
            perZoom += tiles / 200.0
            println("P28 append ${k}x: ${"%.2f".format(tiles / 200.0)} tiles, ${"%.2f".format(ns / 200e6)} ms, ${bytes / 200} B per stroke")
        }
        assertTrue("cost per stroke does not grow with zoom: $perZoom", perZoom.max() <= 2.5)
    }

    private class Calls(val doc: InkDocument) : SurfaceCallbacks {
        var live = 0; var ends = 0; var edits = 0
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) { live++; doc.remove(page, ids) }
        override fun eraseEnd() { ends++ }
        override fun edit(cmd: Command) { edits++; cmd.redo(doc) }
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
        override fun drawing(active: Boolean) = Unit
    }

    private class Host(val layout: PageLayout, val t: ViewTransform) : SurfaceEraser.Host {
        var invalidations = 0
        override fun pageAt(sx: Float, sy: Float): Int {
            val x = t.toWorldX(sx); val y = t.toWorldY(sy)
            return if (x in 0f..layout.width && y in 0f..layout.height(0)) 0 else -1
        }
        override fun fitScale() = t.scale
        override fun invalidate() { invalidations++ }
    }

    @Test fun eraserTouchesTheDocumentOnlyOnUp() {
        val grid = List(500) { i -> stroke(i + 1L, 20f + (i % 20) * 27f, 20f + (i / 20) * 31f, 20f) }
        val doc = InkDocument(listOf(PageInk(grid)))
        val layout = PageLayout(Paper(), 1)
        val tr = ViewTransform(scale = 3f)
        val host = Host(layout, tr)
        val calls = Calls(doc)
        val c = cache()
        val eraserSrc = arrayOfNulls<SurfaceEraser>(1)
        val src = object : PageSource {
            override val paper = Paper()
            override fun strokes(page: Int) = eraserSrc[0]?.preview(page) ?: doc.renderStrokes(page)
            override fun objects(page: Int) = emptyList<PageObject>()
            override val mainContext = ObjectContext.None
            override val workerContext = ObjectContext.None
        }
        val er = SurfaceEraser(host, tr, { doc }, { layout }, { calls }, { 10f }, { true }, { c })
        eraserSrc[0] = er
        val fr = { frame(src, doc.version(0), 3f, 3f) }
        c.draw(screen, fr())
        val tilesTotal = c.tilesOf(0).size
        val v0 = doc.version(0); val r0 = c.renders
        er.begin(60f, 70f)
        for (i in 1..30) { er.moveTo(60f + i * 10f, 70f + i * 4f); c.draw(screen, fr()) }
        assertEquals("no version bump while erasing", v0, doc.version(0))
        assertEquals("no document change while erasing", 0, calls.live)
        val hidden = 500 - er.preview(0)!!.size
        assertTrue("strokes were hit", hidden > 0)
        assertTrue("only tiles under erased strokes re-render (${c.renders - r0} of $tilesTotal per frame)", c.renders - r0 <= 30 * 2)
        er.end()
        assertEquals("one commit on UP", 1, calls.live); assertEquals(1, calls.ends)
        assertEquals(v0 + 1, doc.version(0))
        assertEquals(500 - hidden, doc.strokes(0).size)
        val r1 = c.renders
        c.draw(screen, fr())
        assertEquals("the committed page reuses the preview tiles", r1, c.renders)

        // CANCEL puts everything back and never touches the document.
        val v1 = doc.version(0); val n1 = doc.strokes(0).size
        er.begin(60f, 900f); for (i in 1..10) er.moveTo(60f + i * 20f, 900f)
        er.cancelNext = true; er.end()
        assertEquals(v1, doc.version(0)); assertEquals(n1, doc.strokes(0).size); assertNull(er.preview(0))

        // Pen offset: the eraser hits where the offset pen would draw.
        val off = Matrix().apply { setTranslate(0f, 3f * 400f) }
        val er2 = SurfaceEraser(host, tr, { doc }, { layout }, { calls }, { 10f }, { true }, { c }, { off })
        er2.begin(60f, 10f); for (i in 1..10) er2.moveTo(60f + i * 20f, 10f)
        val shown = er2.preview(0)
        assertTrue("offset eraser hits strokes 400 pt lower", shown != null && shown.size < doc.strokes(0).size)
        er2.end()
    }

    @Test fun restoreClampsTheZoomMultipleAndRotationKeepsIt() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val v = InkSurfaceView(ctx)
        v.restore = ViewState(2f, 10f, 100f)
        v.bind(InkDocument(listOf(PageInk())), Paper(), 0)
        fun size(pw: Int, ph: Int) {
            v.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, pw, ph)
        }
        size(1080, 1800)
        assertEquals("restored zoom is 2x fit on a dense screen", 2f, v.transform.scale / v.fitScale(), 1e-3f)
        size(1800, 1080)
        assertEquals("rotation keeps the zoom relative to the fit width", 2f, v.transform.scale / v.fitScale(), 1e-3f)
    }
}
