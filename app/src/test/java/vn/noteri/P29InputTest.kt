package vn.noteri

import android.content.Context
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.ViewTransform
import vn.noteri.feature.editor.input.GestureAction
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.input.MultiTapDetector
import vn.noteri.feature.editor.input.ZoomPan
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.tools.ToolRegistry

/** P29: a second finger always means navigation, taps are keyed by pointer id, the dock never reacts to writing. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P29InputTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    private class Pen : InputRouter.Ink {
        var starts = 0; var cancels = 0; var finishes = 0; var onPaper = true
        override fun start(ev: MotionEvent, stylus: Boolean): Boolean { starts++; return onPaper }
        override fun move(ev: MotionEvent) = Unit
        override fun finish(ev: MotionEvent) { finishes++ }
        override fun cancel() { cancels++ }
    }

    private class Eraser : InputRouter.Eraser {
        var begins = 0; var ends = 0
        override fun begin(sx: Float, sy: Float) { begins++ }
        override fun moveTo(sx: Float, sy: Float) = Unit
        override fun end() { ends++ }
    }

    private class Objs : InputRouter.Objects {
        var begins = 0; var cancels = 0; var taps = 0
        override fun begin(sx: Float, sy: Float, stylus: Boolean): Boolean { begins++; return true }
        override fun move(sx: Float, sy: Float) = Unit
        override fun end(sx: Float, sy: Float) = Unit
        override fun cancel() { cancels++ }
        override fun tap(sx: Float, sy: Float) { taps++ }
        override fun grab(sx: Float, sy: Float) = true
    }

    private class Host(var tool: ToolKind) : InputRouter.Host {
        val gestures = ArrayList<GestureAction>(); var drawingCalls = 0
        override fun kind() = tool
        override fun undo() = Unit
        override fun redo() = Unit
        override fun stylusSeen() = Unit
        override fun drawing(active: Boolean) { drawingCalls++ }
        override fun gesture(action: GestureAction) { gestures += action }
    }

    private class Rig(ctx: Context, kind: ToolKind, finger: Boolean = true) {
        val pen = Pen(); val eraser = Eraser(); val objs = Objs(); val host = Host(kind)
        val view = View(ctx)
        val zoom = ZoomPan(view, ViewTransform(), object : ZoomPan.Host {
            override fun bounds(out: FloatArray) { out[0] = -1000f; out[1] = 1000f; out[2] = -1000f; out[3] = 1000f }
            override fun fitScale() = 1f
            override fun reducedMotion() = true
            override fun onTransform() = Unit
            override fun onSettled() = Unit
        })
        val router = InputRouter(ctx, zoom, pen, eraser, host, objs).also { it.palm.drawWithFinger = finger; it.palm.palmRejection = true }
    }

    // ---- event helpers: pointers are (id, x, y, toolType) ----
    private class P(val id: Int, val x: Float, val y: Float, val tool: Int = MotionEvent.TOOL_TYPE_FINGER)

    private fun ev(action: Int, t: Long, vararg ps: P, index: Int = 0, down: Long = 0L): MotionEvent {
        val props = Array(ps.size) { MotionEvent.PointerProperties().apply { id = ps[it].id; toolType = ps[it].tool } }
        val coords = Array(ps.size) { MotionEvent.PointerCoords().apply { x = ps[it].x; y = ps[it].y; pressure = 1f; touchMajor = 20f } }
        val a = if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT) else action
        return MotionEvent.obtain(down, t, a, ps.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0x1002, 0)
    }

    private val kinds = ToolKind.entries

    @Test fun secondFingerPansInEveryTool() {
        for (k in kinds) for (late in listOf(50L, 5_000L)) {
            val r = Rig(ctx, k)
            r.router.onTouch(ev(MotionEvent.ACTION_DOWN, 0, P(0, 100f, 100f)))
            r.router.onTouch(ev(MotionEvent.ACTION_MOVE, late / 2, P(0, 110f, 110f)))
            r.router.onTouch(ev(MotionEvent.ACTION_POINTER_DOWN, late, P(0, 110f, 110f), P(1, 300f, 300f), index = 1))
            assertTrue("$k after ${late}ms: second finger must navigate", r.zoom.active)
            // The one-finger action was cancelled, whichever it was.
            val cancelled = r.pen.cancels + r.eraser.ends + r.objs.cancels
            val started = r.pen.starts + r.eraser.begins + r.objs.begins
            if (started > 0) assertEquals("$k: running action cancelled", 1, cancelled)
            r.router.onTouch(ev(MotionEvent.ACTION_POINTER_UP, late + 100, P(0, 110f, 110f), P(1, 300f, 300f), index = 1))
            r.router.onTouch(ev(MotionEvent.ACTION_UP, late + 120, P(0, 110f, 110f)))
            assertEquals("$k: nothing was drawn", 0, r.pen.finishes)
            assertFalse(r.zoom.active)
        }
    }

    @Test fun marginTouchNavigatesWithFingerAndIsIgnoredWithPen() {
        val r = Rig(ctx, ToolKind.INK); r.pen.onPaper = false
        r.router.onTouch(ev(MotionEvent.ACTION_DOWN, 0, P(0, 5f, 5f)))
        assertTrue("finger on the desk pans", r.zoom.active)
        r.router.onTouch(ev(MotionEvent.ACTION_UP, 50, P(0, 5f, 5f)))
        val s = Rig(ctx, ToolKind.INK); s.pen.onPaper = false
        s.router.onTouch(ev(MotionEvent.ACTION_DOWN, 0, P(0, 5f, 5f, MotionEvent.TOOL_TYPE_STYLUS)))
        assertFalse("pen on the desk does nothing", s.zoom.active)
    }

    @Test fun fingerNextToTheStylusIsAPalmNotANavigation() {
        val r = Rig(ctx, ToolKind.INK)
        r.router.onTouch(ev(MotionEvent.ACTION_DOWN, 0, P(0, 100f, 100f, MotionEvent.TOOL_TYPE_STYLUS)))
        r.router.onTouch(ev(MotionEvent.ACTION_POINTER_DOWN, 3_000, P(0, 100f, 100f, MotionEvent.TOOL_TYPE_STYLUS), P(1, 200f, 200f), index = 1))
        assertFalse(r.zoom.active)
        assertEquals("the pen stroke continues", 0, r.pen.cancels)
    }

    @Test fun twoFingerTapUndoesWhicheverFingerLiftsFirst() {
        for (k in listOf(ToolKind.INK, ToolKind.ERASER, ToolKind.TEXT, ToolKind.CURSOR)) for (firstLifts in listOf(0, 1)) {
            val r = Rig(ctx, k)
            val a = P(0, 100f, 100f); val b = P(1, 300f, 100f)
            r.router.onTouch(ev(MotionEvent.ACTION_DOWN, 1_000, a, down = 1_000))
            r.router.onTouch(ev(MotionEvent.ACTION_POINTER_DOWN, 1_030, a, b, index = 1, down = 1_000))
            // The finger that stays becomes pointer index 0 once the other one is gone.
            val stay = if (firstLifts == 0) b else a; val gone = if (firstLifts == 0) a else b
            val order = if (firstLifts == 0) arrayOf(a, b) else arrayOf(a, b)
            r.router.onTouch(ev(MotionEvent.ACTION_POINTER_UP, 1_100, *order, index = if (firstLifts == 0) 0 else 1, down = 1_000))
            r.router.onTouch(ev(MotionEvent.ACTION_UP, 1_120, stay, down = 1_000))
            assertEquals("$k, finger $firstLifts first (gone=${gone.id})", listOf(GestureAction.UNDO), r.host.gestures)
        }
    }

    @Test fun threeFingerTapRedoesInEraseMode() {
        val r = Rig(ctx, ToolKind.ERASER)
        val a = P(0, 100f, 100f); val b = P(1, 250f, 100f); val c = P(2, 400f, 100f)
        r.router.onTouch(ev(MotionEvent.ACTION_DOWN, 1_000, a, down = 1_000))
        r.router.onTouch(ev(MotionEvent.ACTION_POINTER_DOWN, 1_020, a, b, index = 1, down = 1_000))
        r.router.onTouch(ev(MotionEvent.ACTION_POINTER_DOWN, 1_040, a, b, c, index = 2, down = 1_000))
        r.router.onTouch(ev(MotionEvent.ACTION_POINTER_UP, 1_090, a, b, c, index = 2, down = 1_000))
        r.router.onTouch(ev(MotionEvent.ACTION_POINTER_UP, 1_100, a, b, index = 1, down = 1_000))
        r.router.onTouch(ev(MotionEvent.ACTION_UP, 1_110, a, down = 1_000))
        assertEquals(listOf(GestureAction.REDO), r.host.gestures)
    }

    @Test fun tapDetectorKeysFingersById() {
        val d = MultiTapDetector(slop = 10f)
        d.down(0, 0, 100f, 100f, 1); d.down(10, 1, 300f, 100f, 2)
        // Finger 0 is gone; finger 1 (now at index 0) wobbles within the slop around ITS OWN start.
        d.move(1, 303f, 102f)
        assertEquals(2, d.up(120))
        d.down(1_000, 0, 100f, 100f, 1); d.down(1_010, 1, 300f, 100f, 2)
        d.move(1, 330f, 100f)
        assertEquals("a real drag still cancels the tap", 0, d.up(1_100))
    }

    @Test fun writingNeverTouchesTheDockState() {
        // 50 strokes: the router only reports drawing to the surface; the editor state has no "drawing" field any more.
        val r = Rig(ctx, ToolKind.INK)
        val before = EditorUi(toolId = ToolRegistry.all[1].id, dockCompact = false)
        repeat(50) { i ->
            val t = i * 400L
            r.router.onTouch(ev(MotionEvent.ACTION_DOWN, t, P(0, 100f, 100f, MotionEvent.TOOL_TYPE_STYLUS), down = t))
            r.router.onTouch(ev(MotionEvent.ACTION_MOVE, t + 30, P(0, 140f, 100f, MotionEvent.TOOL_TYPE_STYLUS), down = t))
            r.router.onTouch(ev(MotionEvent.ACTION_UP, t + 60, P(0, 140f, 100f, MotionEvent.TOOL_TYPE_STYLUS), down = t))
        }
        assertEquals(50, r.pen.finishes)
        assertEquals(before, EditorUi(toolId = ToolRegistry.all[1].id, dockCompact = false))
        assertTrue("no field of the UI state follows drawing", EditorUi::class.java.declaredFields.none { it.name.contains("drawing") })
        assertNotEquals("shapes are not in the dock", ToolKind.SHAPE, ToolRegistry.all.last().kind)
        assertEquals("P39 added the tape", 9, ToolRegistry.all.size)
    }
}
