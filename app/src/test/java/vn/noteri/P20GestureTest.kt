package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.settings.DockPos
import vn.noteri.feature.editor.input.CursorHold
import vn.noteri.feature.editor.input.GestureAction
import vn.noteri.feature.editor.input.GestureEngine
import vn.noteri.feature.editor.input.GestureMap
import vn.noteri.feature.editor.input.MultiTapDetector
import vn.noteri.feature.editor.ui.DockMath

/** P20: multi-finger tap engine, cursor pan-vs-lasso timing, dock placement. */
class P20GestureTest {
    private fun tapOf(fingers: Int, t0: Long, upAt: Long, detector: MultiTapDetector, dx: Float = 0f, stylus: Boolean = false): Int {
        detector.down(t0, 0, 100f, 100f, 1)
        for (i in 1 until fingers) detector.down(t0 + 10L * i, i, 100f + 80f * i, 100f, i + 1)
        if (stylus) detector.cancel()
        if (dx != 0f) detector.move(fingers - 1, 100f + 80f * (fingers - 1) + dx, 100f)
        return detector.up(upAt)
    }

    @Test fun fingerCounts() {
        val d = MultiTapDetector(slop = 10f)
        assertEquals(1, tapOf(1, 0, 100, d))
        assertEquals(2, tapOf(2, 1_000, 1_150, d))
        assertEquals(3, tapOf(3, 2_000, 2_200, d))
        assertEquals(4, tapOf(4, 3_000, 3_240, d))
    }

    @Test fun noFalsePositives() {
        val d = MultiTapDetector(slop = 10f)
        assertEquals("pinch (fingers moved)", 0, tapOf(2, 0, 150, d, dx = 40f))
        assertEquals("held too long", 0, tapOf(2, 1_000, 1_400, d))
        assertEquals("stylus never counts", 0, tapOf(2, 2_000, 2_100, d, stylus = true))
        assertEquals("five fingers (palm)", 0, tapOf(5, 3_000, 3_100, d))
        assertEquals("small jitter is fine", 2, tapOf(2, 4_000, 4_100, d, dx = 4f))
    }

    @Test fun defaultsMatchSpec() {
        val m = GestureMap.Default
        assertEquals(GestureAction.UNDO, m.action(2, false))
        assertEquals(GestureAction.REDO, m.action(3, false))
        assertEquals("P29: a 4-finger tap does nothing by default", GestureAction.NONE, m.action(4, false))
        assertEquals(GestureAction.FIT, m.action(2, true))
        assertEquals(GestureAction.SWAP_ERASER, m.action(3, true))
    }

    @Test fun mapRoundTripAndDamage() {
        val m = GestureMap.Default.with(2, false, GestureAction.COLORS).with(4, true, GestureAction.CURSOR)
        assertEquals(m, GestureMap.parse(m.encode()))
        assertEquals(GestureMap.Default, GestureMap.parse(null))
        // Unknown keys / actions are skipped, the rest keeps its defaults.
        val odd = GestureMap.parse("9=UNDO,2=NOPE,3=NONE,garbage")
        assertEquals(GestureAction.UNDO, odd.action(2, false))
        assertEquals(GestureAction.NONE, odd.action(3, false))
    }

    @Test fun singleTapsRunImmediately() {
        val e = GestureEngine()
        assertEquals(listOf(GestureAction.UNDO), e.tap(2, 0, GestureMap.Default))
        assertEquals(listOf(GestureAction.REDO), e.tap(3, 1_000, GestureMap.Default))
        assertTrue(e.tap(4, 2_000, GestureMap.Default).isEmpty())
        assertEquals(listOf(GestureAction.TOGGLE_DOCK), e.tap(4, 3_000, GestureMap.Default.with(4, false, GestureAction.TOGGLE_DOCK)))
        assertTrue(e.tap(1, 4_000, GestureMap.Default).isEmpty())
    }

    @Test fun doubleTapRevertsTheSingleThenRunsItsOwnAction() {
        val e = GestureEngine()
        assertEquals(listOf(GestureAction.UNDO), e.tap(2, 0, GestureMap.Default))
        // The 2nd tap within 300ms: put the undone step back, then fit.
        assertEquals(listOf(GestureAction.REDO, GestureAction.FIT), e.tap(2, 250, GestureMap.Default))
        // A third quick tap is a new single, not a triple.
        assertEquals(listOf(GestureAction.UNDO), e.tap(2, 450, GestureMap.Default))
        // Slow second tap = two separate undos.
        val f = GestureEngine()
        f.tap(2, 0, GestureMap.Default)
        assertEquals(listOf(GestureAction.UNDO), f.tap(2, 900, GestureMap.Default))
        // Different finger counts never pair up.
        val g = GestureEngine()
        g.tap(2, 0, GestureMap.Default)
        assertEquals(listOf(GestureAction.REDO), g.tap(3, 100, GestureMap.Default))
    }

    @Test fun doubleWithNoActionStaysTwoSingles() {
        val m = GestureMap.Default.with(4, false, GestureAction.TOGGLE_DOCK).with(4, true, GestureAction.NONE)
        val e = GestureEngine()
        assertEquals(listOf(GestureAction.TOGGLE_DOCK), e.tap(4, 0, m))
        assertEquals(listOf(GestureAction.TOGGLE_DOCK), e.tap(4, 200, m))
    }

    @Test fun cursorPanVersusLasso() {
        val h = CursorHold(slop = 10f, holdMs = 350)
        h.down(0, 100f, 100f)
        assertEquals(CursorHold.Decision.UNDECIDED, h.move(50, 103f, 102f))   // inside the slop circle
        assertEquals(CursorHold.Decision.PAN, h.move(120, 140f, 100f))        // left early: pan
        assertEquals(CursorHold.Decision.PAN, h.timeout(400))                 // a late timer does not flip a decided pan
        h.down(1_000, 100f, 100f)
        assertEquals(CursorHold.Decision.LASSO, h.timeout(1_350))             // held still: lasso
        h.down(2_000, 100f, 100f)
        assertEquals(CursorHold.Decision.UNDECIDED, h.timeout(2_300))         // timer too early
        assertEquals(CursorHold.Decision.LASSO, h.move(2_400, 160f, 100f))    // first big move after the hold: lasso
        h.down(3_000, 0f, 0f)
        assertEquals(CursorHold.Decision.PAN, h.move(3_349, 30f, 0f))         // 1ms before the hold: still pan
    }

    @Test fun dockPlacement() {
        val out = IntArray(2)
        DockMath.place(DockPos(0, 0.5f), 300, 60, 1000, 800, 12, 26, out)
        assertEquals(350, out[0]); assertEquals(800 - 60 - 26, out[1])
        DockMath.place(DockPos(0, 0f), 300, 60, 1000, 800, 12, 26, out)
        assertEquals("never leaves the screen", 12, out[0])
        DockMath.place(DockPos(-1, 0.5f), 60, 400, 1000, 800, 12, 26, out)
        assertEquals(12, out[0]); assertEquals(200, out[1])
        DockMath.place(DockPos(1, 1f), 60, 400, 1000, 800, 12, 26, out)
        assertEquals(1000 - 60 - 12, out[0]); assertEquals(800 - 400 - 12, out[1])
        // Dock bigger than the room: pinned to the margin, no crash.
        DockMath.place(DockPos(0, 0.5f), 2_000, 60, 1000, 800, 12, 26, out)
        assertEquals(12, out[0])
    }

    @Test fun dockDrop() {
        assertEquals(DockPos(-1, 0.5f), DockMath.drop(50f, 400f, 1000, 800))
        assertEquals(DockPos(1, 0.25f), DockMath.drop(950f, 200f, 1000, 800))
        assertEquals(DockPos(0, 0.5f), DockMath.drop(500f, 700f, 1000, 800))
        assertEquals(DockPos(-1, 0.95f), DockMath.drop(-300f, 5_000f, 1000, 800))
        assertEquals(DockPos(0, 0.5f), DockPos.parse(DockPos(0, 0.5f).encode()))
        assertEquals(DockPos(), DockPos.parse("junk"))
        assertFalse(DockPos.parse("7:9").edge != 1)
    }
}
