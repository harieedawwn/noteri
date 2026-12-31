package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.objects.TextMetrics
import vn.noteri.feature.editor.select.TextSteps
import kotlin.math.abs

/** v6 P40: stickies, text boxes and mind-map nodes are typed on the page itself. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
class TypingOnPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val paper = 0xFFFFF3A8.toInt()
    private val dark = 0xFF1E2433.toInt()

    private fun show(h: TypingHarness): TypingHarness {
        h.activity = rule.activity
        rule.setContent { val ui by h.state.collectAsState(); NoteriTheme { h.Content(ui) } }
        rule.waitForIdle()
        return h
    }
    private fun tap(h: TypingHarness, x: Float, y: Float) { val p = h.at(x, y); rule.onRoot().performTouchInput { click(p) }; rule.waitForIdle() }
    private fun type(h: TypingHarness, s: String) { rule.runOnIdle { h.field!!.let { f -> f.text.insert(f.selectionEnd, s) } }; rule.waitForIdle() }

    // ---- new objects ----

    @Test fun newSticky() {
        val h = show(TypingHarness("sticky"))
        tap(h, 300f, 300f)
        assertNotNull("typing at once", h.field); assertTrue("caret is in it", h.field!!.isFocused)
        assertTrue("nothing saved yet", h.objects.isEmpty())
        type(h, "Mua sữa"); type(h, "\nvà bánh mì")
        tap(h, 300f, 600f)
        assertNull("a tap outside ends it", h.field)
        val s = h.objects.single() as TextBox
        assertTrue(s.isSticky); assertEquals("Mua sữa\nvà bánh mì", s.text); assertEquals("the same tap starts nothing new", 1, h.stack.size)
        rule.runOnIdle { h.stack.undo() }
        assertTrue("one undo step", h.objects.isEmpty())
    }

    @Test fun newTextBoxWithOneTap() {
        val h = show(TypingHarness("text"))
        tap(h, 100f, 200f); type(h, "Định luật II Newton")
        rule.runOnIdle { h.text.end() }; rule.waitForIdle()
        val t = h.objects.single() as TextBox
        assertEquals("Định luật II Newton", t.text); assertEquals(100f, t.frame.x, 2f); assertEquals(200f, t.frame.y, 2f); assertEquals(1, h.stack.size)
    }

    @Test fun newMindNodeAndChild() {
        val h = show(TypingHarness("mind"))
        tap(h, 200f, 300f); type(h, "Dao động")
        rule.runOnIdle { h.text.end() }; rule.waitForIdle()
        val root = h.objects.single() as MindNode
        assertEquals("Dao động", root.text); assertTrue(root.isRoot)
        rule.runOnIdle { h.text.mind(0, root.id, 0f, 0f) }; rule.waitForIdle()
        type(h, "Con lắc đơn")
        val shown = h.text.typing.target as MindNode
        rule.runOnIdle { h.text.end() }; rule.waitForIdle()
        assertEquals("it stays where it was typed", shown, h.objects.first { it.id != root.id }); assertEquals(2, h.stack.size)
    }

    @Test fun leftEmptyIsGoneWithoutAnUndoStep() {
        for (tool in listOf("sticky", "text", "mind")) {
            val h = TypingHarness(tool)
            h.text.run { when (tool) { "sticky" -> sticky(0, 200f, 200f); "text" -> text(0, 0L, 200f, 200f); else -> mind(0, 0L, 200f, 200f) } }
            assertNotNull("$tool shows while typing", h.text.typing.target)
            h.text.typed("a"); h.text.typed("  "); h.text.end()
            assertTrue(tool, h.objects.isEmpty()); assertFalse(tool, h.stack.canUndo); assertNull(h.state.value.textEdit)
        }
    }

    // ---- existing objects ----

    @Test fun editingAnOldOneIsOneUndoStep() {
        val old = TextBox.sticky(5, 300f, 300f, 595f, "Ôn chương 1", paper, 16f)
        val h = show(TypingHarness("sticky", listOf(old)))
        tap(h, 300f, 380f)
        assertEquals("Ôn chương 1", h.field!!.text.toString())
        type(h, " và 2"); type(h, "\nlàm đề")
        rule.onNodeWithContentDescription("Chữ lớn lên").performClick(); rule.waitForIdle()
        assertTrue("the caret stays", h.field!!.isFocused)
        rule.runOnIdle { h.text.end() }; rule.waitForIdle()
        val now = h.objects.single() as TextBox
        assertEquals("Ôn chương 1 và 2\nlàm đề", now.text); assertEquals(18f, now.fontSize, 0f); assertEquals(1, h.stack.size)
        rule.runOnIdle { h.stack.undo() }
        assertEquals(old, h.objects.single())
    }

    @Test fun lookingWithoutChangingLeavesNoStep() {
        val old = TextBox(5, Frame(100f, 200f, 200f, 90f), "Giữ nguyên", dark, 18f)
        val h = TypingHarness("text", listOf(old))
        h.text.text(0, 5, 100f, 200f); assertEquals("drawn exactly as it was", old, h.text.typing.target); h.text.end()
        assertFalse(h.stack.canUndo); assertEquals(old, h.objects.single())
        h.text.text(0, 5, 100f, 200f); h.text.typed(""); h.text.end()
        assertTrue("an emptied text box goes", h.objects.isEmpty())
        h.stack.undo(); assertEquals(old, h.objects.single())
    }

    @Test fun cursorSelectsFirstThenTypes() {
        val h = show(TypingHarness("cursor", listOf(TextBox.sticky(5, 300f, 300f, 595f, "Ôn chương 1", paper, 16f))))
        tap(h, 300f, 300f); assertNull("the first tap only selects", h.field); assertEquals(setOf(5L), h.selection.objects)
        rule.mainClock.advanceTimeBy(600)
        tap(h, 300f, 300f); assertNotNull("the second one types", h.field)
    }

    @Test fun changingToolAndBackEndIt() {
        val h = show(TypingHarness("text"))
        tap(h, 100f, 200f); type(h, "một")
        rule.onNodeWithContentDescription("Tẩy").performClick(); rule.waitForIdle()
        assertNull(h.field); assertEquals("eraser", h.state.value.toolId); assertEquals(1, h.objects.size)
        rule.runOnIdle { h.text.text(0, 0L, 100f, 400f) }; rule.waitForIdle(); type(h, "hai")
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle()
        assertNull(h.field); assertEquals(2, h.objects.size)
    }

    // ---- lining up ----

    /** The page drawn from its objects, not from cached tiles: those are resampled, which would look like a move. */
    private fun picture(h: TypingHarness): Bitmap = rule.runOnIdle {
        val v = h.surface
        h.doc.edit(0) { _, _ -> }
        Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
    }

    @Test fun rotatedAndZoomedTextDoesNotMove() {
        val long = "Công thức chu kỳ dao động điều hoà của con lắc lò xo treo thẳng đứng"
        val cases = listOf(
            TextBox(5, Frame(150f, 250f, 220f, 10f, 0.4f), long, dark, 19f, true).fitted(),
            TextBox.sticky(6, 300f, 300f, 595f, long, paper, 15f).let { it.copy(frame = it.frame.copy(rot = -0.3f)) },
            MindNode.create(7, 300f, 300f, long, 0xFFB7DDFF.toInt(), 0L).let { it.copy(frame = it.frame.copy(rot = 0.2f)) },
        )
        val h = show(TypingHarness("cursor", cases))
        rule.runOnIdle { h.surface.transform.let { it.scale = 0.96f; it.tx = -40.3f; it.ty = -30.7f }; h.surface.invalidate() }
        for (o in cases) {
            rule.waitForIdle()
            val before = picture(h)
            rule.runOnIdle { h.text.text(0, o.id, Float.NaN, Float.NaN) }; rule.waitForIdle()
            val f = h.field!!; val t = h.surface.transform
            rule.runOnIdle { f.isCursorVisible = false }; rule.waitForIdle()
            val frame = if (o is TextBox) o.frame else (o as MindNode).frame
            val inset = if (o is MindNode) MindNode.PAD_X to MindNode.PAD_Y else if ((o as TextBox).isSticky) TextBox.STICKY_PAD to TextBox.STICKY_PAD else 0f to 0f
            // The same lines as the canvas breaks and places them. (An editable layout rounds the first line's spacing down where
            // the drawn one rounds up, so the caret may be 1 pt higher below it; the letters themselves come from the canvas.)
            val drawn = when (o) {
                is TextBox -> TextMetrics.layout(o.text, o.fontSize, o.bold, frame.w - 2 * inset.first)
                else -> TextMetrics.layout((o as MindNode).text, o.fontSize(), true, frame.w - 2 * inset.first, center = true)
            }
            val mine = f.layout
            assertEquals(drawn.lineCount, mine.lineCount)
            for (i in 0 until drawn.lineCount) { assertEquals(drawn.getLineStart(i), mine.getLineStart(i)); assertEquals("line $i", drawn.getLineBaseline(i).toFloat(), mine.getLineBaseline(i).toFloat(), 1f) }
            for (c in 0..long.length step 5) assertEquals("letter $c", drawn.getPrimaryHorizontal(c), mine.getPrimaryHorizontal(c), 0.51f)
            // And the field lies on the turned, zoomed frame: both ends of its first line, worked out from the frame itself.
            for (lx in listOf(0f, 100f)) {
                val p = floatArrayOf(lx, 0f); f.matrix.mapPoints(p)
                val wx = t.toWorldX(p[0]); val wy = t.toWorldY(p[1])
                assertEquals(lx + inset.first - frame.w / 2, frame.localX(wx, wy), 0.05f); assertEquals(inset.second - frame.h / 2, frame.localY(wx, wy), 0.05f)
            }
            if (o !is TextBox || o.isSticky) assertSame("${o::class.simpleName} starts", before, picture(h))
            rule.runOnIdle { h.text.end() }; rule.waitForIdle()
            assertSame("${o::class.simpleName} ends", before, picture(h))
        }
    }

    private fun assertSame(what: String, a: Bitmap, b: Bitmap) {
        var n = 0; var worst = 0
        for (y in DEBUG_LINE until a.height) for (x in 0 until a.width) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            if (p != q) { val d = maxOf(abs((p shr 16 and 255) - (q shr 16 and 255)), abs((p shr 8 and 255) - (q shr 8 and 255)), abs((p and 255) - (q and 255))); if (d > 40) n++; worst = maxOf(worst, d) }
        }
        assertTrue("$what: $n pixels moved, worst $worst", n <= 30)
    }

    /** The debug overlay (frame time) at the top changes with every frame. */
    private val DEBUG_LINE = 30

    @Test fun moreTextInATurnedBoxKeepsTheFirstLine() {
        val a = TextBox(5, Frame(150f, 250f, 120f, 10f, 0.5f), "Một", dark, 18f).fitted()
        val b = a.copy(text = "Một hai ba bốn năm sáu bảy tám chín mười").fitted()
        val p = FloatArray(8); val q = FloatArray(8); a.frame.corners(p); b.frame.corners(q)
        assertTrue(b.frame.h > a.frame.h); assertEquals(p[0], q[0], 0.01f); assertEquals(p[1], q[1], 0.01f)
    }

    // ---- keyboard ----

    @Test fun thePageMakesRoomForTheKeyboardAndComesBack() {
        val h = show(TypingHarness("sticky"))
        val s = h.surface; val ty = s.transform.ty
        tap(h, 300f, 760f)
        rule.runOnIdle { h.keyboard(330) }; rule.waitForIdle()
        fun caretBottom(): Float { val f = h.field!!; val p = floatArrayOf(0f, f.layout.getLineBottom(f.layout.getLineForOffset(f.selectionEnd)).toFloat()); f.matrix.mapPoints(p); return p[1] }
        fun noteBottom() = s.transform.toScreenY((h.text.typing.target as TextBox).frame.let { it.y + it.h })
        val bar = rule.onNodeWithTag("typing-bar").getBoundsInRoot()
        assertEquals("right above the keyboard", 800f - 330f, bar.bottom.value, 8f)
        val top = IntArray(2).also { s.getLocationInWindow(it) }[1]
        assertTrue("caret ${caretBottom() + top} above the bar ${bar.top}", caretBottom() + top < bar.top.value)
        val moved = ty - s.transform.ty
        assertTrue("the whole note shows, moved just enough: $moved", moved > 0f && noteBottom() + top < bar.top.value && noteBottom() + top > bar.top.value - 25f)
        type(h, "một\nhai\nba\nbốn"); assertTrue("follows new lines", caretBottom() + top < bar.top.value)
        rule.runOnIdle { h.keyboard(0) }; rule.waitForIdle()
        assertNull("closing the keyboard ends typing", h.field); assertEquals(1, h.objects.size)
        assertEquals("the page is back", ty, s.transform.ty, 1f); assertEquals(0, rule.onAllNodesWithTag("typing-bar").fetchSemanticsNodes().size)
    }

    @Test fun draggingBesideTheTextMovesThePageAndKeepsTyping() {
        val h = show(TypingHarness("text"))
        tap(h, 100f, 100f)
        val before = h.surface.transform.ty
        rule.runOnIdle { h.keyboard(300) }; rule.waitForIdle()
        rule.onRoot().performTouchInput { down(Offset(300f, 420f)); repeat(8) { moveBy(Offset(0f, -8f), 40) }; advanceEventTime(300); up() }
        rule.waitForIdle()
        assertNotNull(h.field); assertTrue(h.surface.transform.ty < before)
    }

    // ---- autosave ----

    @Test fun autosaveSeesTheTextBeforeTypingEnds() {
        val h = TypingHarness("text", listOf(TextBox(5, Frame(100f, 200f, 200f, 30f), "cũ", dark, 18f)))
        h.text.text(0, 5, 0f, 0f); h.doc.dirty.clear(); h.text.typed("mới")
        assertTrue(0 in h.doc.dirty); assertEquals("mới", (h.text.applied(0).single() as TextBox).text); assertEquals("cũ", (h.objects.single() as TextBox).text)
        h.text.end(); h.text.text(0, 0L, 50f, 50f); assertEquals("an empty one is not written", 1, h.text.applied(0).size)
        h.text.typed("x"); assertEquals(2, h.text.applied(0).size); h.doc.dirty.clear()
        h.text.typed(""); h.text.end(); assertTrue("and is wiped from disk again", 0 in h.doc.dirty); assertEquals(1, h.text.applied(0).size)
    }

    @Test fun textSizesStepUpAndDownTheSameWay() {
        var s = 8f; val up = ArrayList<Float>(); while (s < 72f) { up += s; s = TextSteps.next(s, true, 8f, 72f) }
        val down = ArrayList<Float>(); while (s > 8f) { s = TextSteps.next(s, false, 8f, 72f); down += s }
        assertEquals(up, down.reversed()); assertEquals(18f, TextSteps.next(16f, true, 8f, 48f), 0f)
    }
}
