package vn.noteri

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.SurfaceConfig
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.input.ZoomPan
import vn.noteri.feature.editor.canvas.ViewTransform
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.SelTransform
import vn.noteri.feature.editor.objects.TapeObj
import vn.noteri.feature.editor.objects.TapeState
import vn.noteri.feature.editor.tools.TapePlan
import vn.noteri.feature.editor.tools.TapeTool
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.undo.Command
import vn.noteri.feature.export.ExportSource

/** P39 "Băng che": drawn over ink, lifted by a tap in every tool, covered again on reopen. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class P39TapeTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val paperColor = TapeTool.colors[0]
    private fun tape(id: Long = 9, x: Float = 100f, y: Float = 200f, w: Float = 200f, h: Float = 40f, rot: Float = 0f) = TapeObj(id, Frame(x, y, w, h, rot), paperColor)

    private fun line(id: Long, y: Float, x0: Float = 50f, x1: Float = 400f, height: Float = 0f): InkStroke {
        val p = FloatArray(2 * InkStroke.STRIDE) { InkStroke.NONE }
        p[0] = x0; p[1] = y - height / 2; p[InkStroke.STRIDE] = x1; p[InkStroke.STRIDE + 1] = y + height / 2; p[2] = 0f; p[InkStroke.STRIDE + 2] = 9f
        return InkStroke(id, InkTool.PEN, 0xFF000000.toInt(), 6f, p)
    }

    @Test fun codecRoundTripAndHit() {
        val t = tape(rot = 0.3f).withLocked(true) as TapeObj
        val back = ObjectCodec.decode(ObjectCodec.encode(listOf(t)))
        assertEquals(0, back.dropped); assertEquals(listOf(t), back.objects)
        val a = tape(); assertTrue(a.hit(101f, 201f, 0f) && a.hit(299f, 239f, 0f)); assertTrue(!a.hit(99f, 220f, 0f) && a.hit(95f, 220f, 8f))
        val up = tape(rot = Math.PI.toFloat() / 2); assertTrue(up.hit(200f, 130f, 0f) && !up.hit(110f, 220f, 0f))
        assertEquals(120f, (a.transformed(SelTransform.move(20f, 0f)) as TapeObj).frame.x, 0f)
        // Two strips side by side: the one under the finger wins over the near one on top.
        assertEquals(1L, TapeState.at(listOf(tape(1), tape(2, y = 242f)), 150f, 239f, 8f)!!.id)
    }

    @Test fun stripsFollowTheLineUnderTheFinger() {
        val ink = listOf(line(1, 300f, height = 20f), line(2, 500f, height = 20f))
        val (top, h) = TapePlan.row(ink, 0f, 305f, 16f); assertTrue("covers the written line: $top+$h", top < 288f && top + h > 312f)
        assertEquals("ruled paper: the row under the finger", 200f to 25f, TapePlan.row(emptyList(), 25f, 212f, 24f)); assertEquals(200f to 50f, TapePlan.row(emptyList(), 25f, 212f, 48f))
        assertEquals("blank paper or a PDF: the slider", 100f to 24f, TapePlan.row(emptyList(), 0f, 112f, 24f))
        assertEquals(Frame(50f, 100f, 150f, 24f), TapePlan.strip(200f, 110f, 50f, 115f, 100f to 24f, 24f, 595f))
        assertEquals("a slanted drag slants", 45.0, Math.toDegrees(TapePlan.strip(0f, 0f, 100f, 100f, 0f to 24f, 24f, 595f)!!.rot.toDouble()), 0.01)
        assertEquals(null, TapePlan.strip(0f, 0f, 3f, 0f, 0f to 24f, 24f, 595f))
    }

    @Test fun drawnAboveStrokesAndLeftOutOfExportsByDefault() {
        fun px(objs: List<TapeObj>, tapes: Boolean = true): Int {
            val m = android.graphics.Matrix(); val b = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
            PageRenderer().draw(Canvas(b), Paper(), 595f, 842f, listOf(line(1, 220f)), m, objects = objs, tapes = tapes)
            return b.getPixel(200, 220)
        }
        val ink = px(emptyList())
        assertNotEquals("the stroke is there", 0xFFFFFFFF.toInt(), ink)
        assertEquals("tape hides it", paperColor, px(listOf(tape()))); assertEquals(ink, px(listOf(tape()), tapes = false))
        val src = ExportSource(Paper(), 1, null, { listOf(line(1, 220f)) }, { listOf(tape()) })
        assertTrue(src.hasTape()); assertTrue(!src.withoutTape().hasTape()); assertTrue(!vn.noteri.feature.export.ExportOptions().tape)
    }

    /** The real surface on an in-memory document. */
    private inner class Rig(kind: ToolKind, vararg objs: TapeObj, finger: Boolean = false, paper: Paper = Paper()) {
        val doc = InkDocument(listOf(PageInk(listOf(line(1, 220f)))), initialObjects = listOf(objs.toList()))
        val erased = HashSet<Long>(); var asked = 0; var selections = 0
        val v = InkSurfaceView(ctx).also {
            it.config = SurfaceConfig(kind = kind, argb = paperColor, size = 24f, drawWithFinger = finger, reducedMotion = true)
            it.callbacks = object : SurfaceCallbacks {
                override fun commit(page: Int, stroke: InkStroke) = Unit
                override fun eraseLive(page: Int, ids: Set<Long>) { erased += ids }
                override fun eraseEnd() = Unit
                override fun undo() = Unit
                override fun redo() = Unit
                override fun visiblePage(page: Int) = Unit
                override fun stylusSeen() = Unit
                override fun edit(cmd: Command) = cmd.redo(doc)
                override fun selectionChanged() { selections++ }
                override fun requestText(page: Int, objectId: Long, x: Float, y: Float) { asked++ }
                override fun requestSticky(page: Int, x: Float, y: Float) { asked++ }
                override fun requestImage(page: Int, x: Float, y: Float) { asked++ }
                override fun requestMind(page: Int, parentId: Long, x: Float, y: Float) { asked++ }
            }
            it.bind(doc, paper, 0)
            it.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY)); it.layout(0, 0, 1000, 1600)
        }
        val open get() = v.tapes.lifted
        private fun ev(a: Int, down: Long, x: Float, y: Float, pen: Boolean) {
            val p = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = if (pen) MotionEvent.TOOL_TYPE_STYLUS else MotionEvent.TOOL_TYPE_FINGER })
            val c = arrayOf(MotionEvent.PointerCoords().apply { this.x = v.transform.toScreenX(x); this.y = v.transform.toScreenY(y); pressure = 1f; touchMajor = 20f })
            v.onTouchEvent(MotionEvent.obtain(down, SystemClock.uptimeMillis(), a, 1, p, c, 0, 0, 1f, 1f, 0, 0, 0x1002, 0))
        }
        fun tap(x: Float, y: Float, pen: Boolean = false, hold: Long = 60) = drag(x, y, x, y, pen, hold)
        fun drag(x0: Float, y0: Float, x1: Float, y1: Float, pen: Boolean = false, hold: Long = 60) {
            SystemClock.sleep(1000); val t = SystemClock.uptimeMillis()
            ev(MotionEvent.ACTION_DOWN, t, x0, y0, pen); SystemClock.sleep(hold)
            if (x0 != x1 || y0 != y1) for (i in 1..5) { ev(MotionEvent.ACTION_MOVE, t, x0 + (x1 - x0) * i / 5, y0 + (y1 - y0) * i / 5, pen); SystemClock.sleep(20) }
            ev(MotionEvent.ACTION_UP, t, x1, y1, pen)
        }
        fun pixel(x: Float, y: Float): Int { val b = Bitmap.createBitmap(1000, 1600, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); return b.getPixel(v.transform.toScreenX(x).toInt(), v.transform.toScreenY(y).toInt()) }
    }

    @Test fun aTapLiftsTapeInEveryToolButTapeAndEraser() {
        for (k in ToolKind.entries) for (pen in listOf(false, true)) for (finger in listOf(false, true)) {
            // Ink has no native library here: writing taps are covered by the router test below.
            if (k == ToolKind.INK && (pen || finger)) continue
            val r = Rig(k, tape(), finger = finger)
            r.tap(150f, 220f, pen)
            val on = k != ToolKind.TAPE && k != ToolKind.ERASER
            assertEquals("$k pen=$pen finger=$finger", if (on) setOf(9L) else emptySet<Long>(), r.open)
            assertEquals("$k: the tap did nothing else", 0, r.asked); if (k != ToolKind.TAPE) assertTrue("$k", r.v.selection.isEmpty)
            if (on) { r.tap(150f, 220f, pen); assertTrue("$k closes again", r.open.isEmpty()) }
            assertEquals("$k: the page is unchanged", 1 to 1, r.doc.strokes(0).size to r.doc.objects(0).size); assertEquals(0L, r.doc.changeCount)
        }
    }

    @Test fun surfaceShowsClosedAndLiftedTape() {
        val r = Rig(ToolKind.CURSOR, tape())
        assertEquals(paperColor, r.pixel(150f, 220f)); r.tap(150f, 220f)
        assertNotEquals(paperColor, r.pixel(150f, 220f)); r.v.tapes.coverAll(); assertEquals(paperColor, r.pixel(150f, 220f))
        r.v.tapes.openAll(listOf(9)); assertEquals(setOf(9L), r.open)
        // Reopened: saved objects, a new editor.
        val again = Rig(ToolKind.CURSOR, *ObjectCodec.decode(ObjectCodec.encode(r.doc.objects(0))).objects.map { it as TapeObj }.toTypedArray())
        assertTrue(again.open.isEmpty()); assertEquals(paperColor, again.pixel(150f, 220f))
    }

    @Test fun dragDrawsAndCursorMovesOrHolds() {
        val r = Rig(ToolKind.TAPE)
        r.drag(100f, 400f, 300f, 402f, pen = true)
        val t = r.doc.objects(0).single() as TapeObj
        assertEquals(paperColor, t.argb); assertEquals(0f, t.frame.rot, 0f); assertEquals(100f, t.frame.x, 2f); assertEquals(200f, t.frame.w, 3f)
        r.tap(200f, 400f, pen = true); assertEquals("the tape tool selects with a tap", setOf(t.id), r.v.selection.objects)

        val c = Rig(ToolKind.CURSOR, tape())
        c.drag(150f, 220f, 150f, 320f)
        assertEquals(300f, (c.doc.objects(0).single() as TapeObj).frame.y, 3f); assertEquals(setOf(9L), c.v.selection.objects); assertTrue(c.open.isEmpty())
        val h = Rig(ToolKind.CURSOR, tape()); h.tap(150f, 220f, hold = 700)
        assertEquals("a hold selects instead of lifting", setOf(9L), h.v.selection.objects); assertTrue(h.open.isEmpty())
    }

    @Test fun theEraserLeavesInkUnderClosedTapeAlone() {
        for (lifted in listOf(false, true)) {
            val r = Rig(ToolKind.ERASER, tape()); if (lifted) r.v.tapes.toggle(9)
            r.drag(150f, 210f, 160f, 230f, pen = true)
            assertEquals("lifted=$lifted", lifted, r.erased.isNotEmpty())
        }
    }

    @Test fun ruledPaperPutsTheStripOnARow() {
        val paper = Paper(PaperStyle.LINED); val step = PageRenderer.rowStep(paper)
        val r = Rig(ToolKind.TAPE, paper = paper); r.drag(100f, step * 20.4f, 300f, step * 20.6f, pen = true)
        assertEquals(step * 20, (r.doc.objects(0).single() as TapeObj).frame.y, 0.01f)
    }

    // ---- writing tools: the router decides between a dot and a tap ----
    private class Pen : InputRouter.Ink {
        var cancels = 0; var finishes = 0
        override fun start(ev: MotionEvent, stylus: Boolean) = true
        override fun move(ev: MotionEvent) = Unit
        override fun finish(ev: MotionEvent) { finishes++ }
        override fun cancel() { cancels++ }
    }

    @Test fun penTapOnTapeIsATapButWritingStaysWriting() {
        var onTape = true; var toggles = 0; val pen = Pen()
        val zoom = ZoomPan(View(ctx), ViewTransform(), object : ZoomPan.Host {
            override fun bounds(out: FloatArray) = Unit
            override fun fitScale() = 1f
            override fun reducedMotion() = true
            override fun onTransform() = Unit
            override fun onSettled() = Unit
        })
        val router = InputRouter(ctx, zoom, pen, object : InputRouter.Eraser {
            override fun begin(sx: Float, sy: Float) = Unit
            override fun moveTo(sx: Float, sy: Float) = Unit
            override fun end() = Unit
        }, object : InputRouter.Host {
            override fun kind() = ToolKind.INK
            override fun undo() = Unit
            override fun redo() = Unit
            override fun stylusSeen() = Unit
            override fun drawing(active: Boolean) = Unit
            override fun tapTape(sx: Float, sy: Float, stylus: Boolean): Boolean { if (onTape) toggles++; return onTape }
        })
        fun touch(t: Long, len: Float = 0f, ms: Long = 50) {
            fun e(a: Int, at: Long, x: Float) = router.onTouch(MotionEvent.obtain(t, at, a, 1, arrayOf(MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_STYLUS }),
                arrayOf(MotionEvent.PointerCoords().apply { this.x = x; y = 50f; pressure = 1f }), 0, 0, 1f, 1f, 0, 0, 0x1002, 0))
            e(MotionEvent.ACTION_DOWN, t, 50f); if (len > 0) e(MotionEvent.ACTION_MOVE, t + ms / 2, 50f + len); e(MotionEvent.ACTION_UP, t + ms, 50f + len)
        }
        touch(10_000); assertEquals(Triple(1, 1, 0), Triple(toggles, pen.cancels, pen.finishes))
        touch(12_000, len = 200f); assertEquals("a stroke across tape is ink", 1 to 1, toggles to pen.finishes)
        touch(12_400); assertEquals("a dot right after a stroke is ink", 1 to 2, toggles to pen.finishes)
        touch(20_000, ms = 900); assertEquals("a slow press is ink", 1 to 3, toggles to pen.finishes)
        onTape = false; touch(30_000); assertEquals("a dot on paper is ink", 4, pen.finishes)
    }
}
