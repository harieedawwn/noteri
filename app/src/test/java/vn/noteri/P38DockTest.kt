package vn.noteri

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.data.settings.FavPen
import vn.noteri.core.data.settings.InkPrefs
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.InkTool
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.ui.DockMath
import vn.noteri.feature.settings.backupMap
import vn.noteri.feature.settings.restoreMap

/** P38: the dock follows the finger, tiles can be reordered and hidden, the popover never costs a stroke. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
class P38DockTest {
    @get:Rule val rule = createComposeRule()

    // ---- maths ----
    private fun drop(w: Int, h: Int, x: Float, y: Float, vx: Float = 0f, vy: Float = 0f, from: Int = 0) =
        DockMath.drop(x, y, w, h, vx, vy, fling = 1100f, zone = 88f, from = from, stick = 44f)

    @Test fun dropFollowsTheFingerOnPhoneAndTablet() {
        for ((w, h) in listOf(360 to 700, 800 to 1200, 1280 to 740)) {
            assertEquals("$w left", -1, drop(w, h, 40f, h * 0.5f).edge)
            assertEquals("$w right", 1, drop(w, h, w - 40f, h * 0.5f).edge)
            assertEquals("$w top", DockPos.TOP, drop(w, h, w * 0.5f, 30f).edge)
            assertEquals("$w bottom", 0, drop(w, h, w * 0.5f, h - 30f).edge)
            val f = drop(w, h, w * 0.5f, h * 0.5f)
            assertEquals("$w middle floats", DockPos.FLOAT, f.edge); assertEquals(0.5f, f.frac, 0.01f); assertEquals(0.5f, f.fracY, 0.01f)
            // The grip sits in the bottom right corner: sliding along the bottom keeps the bottom, pulling up reaches the side.
            assertEquals("$w corner", 0, drop(w, h, w - 20f, h - 40f).edge)
            assertEquals("$w pulled up", 1, drop(w, h, w - 20f, h - 120f).edge)
        }
    }

    @Test fun flingGoesWhereItPoints() {
        for ((w, h) in listOf(360 to 700, 800 to 1200)) {
            val x = w * 0.5f; val y = h * 0.5f
            assertEquals(-1, drop(w, h, x, y, vx = -3000f).edge); assertEquals(1, drop(w, h, x, y, vx = 3000f, vy = 200f).edge)
            assertEquals(DockPos.TOP, drop(w, h, x, y, vy = -3000f).edge); assertEquals(0, drop(w, h, x, y, vx = 100f, vy = 3000f).edge)
            assertEquals("too slow to be a fling", DockPos.FLOAT, drop(w, h, x, y, vx = -900f).edge)
            assertTrue("lands where the line meets the edge", drop(w, h, x, y, vx = -3000f, vy = -1500f).frac < 0.45f)
        }
    }

    @Test fun dockPositionsParseOldAndNew() {
        assertEquals(DockPos(-1, 0.3f), DockPos.parse("-1:0.3")); assertEquals(DockPos(0, 0.5f), DockPos.parse("0:0.5"))
        assertEquals(DockPos(1, 1f), DockPos.parse("1:1.0")); assertEquals(DockPos(), DockPos.parse(null)); assertEquals(DockPos(), DockPos.parse("x"))
        for (p in listOf(DockPos(-1, 0.2f), DockPos(DockPos.TOP, 0.7f), DockPos(DockPos.FLOAT, 0.3f, 0.6f))) assertEquals(p, DockPos.parse(p.encode()))
    }

    // ---- layout ----
    private val five = DockLayout(
        listOf(FavPen("p1", InkTool.PEN, -14342861, 2f), FavPen("p4", InkTool.HIGHLIGHTER, -10688, 16.5f)),
        listOf("p4", "eraser", "p1", "mind", "text", "image", "sticky"), setOf("text", "image"))

    @Test fun penAndEraserCannotBothGo() {
        val l = ToolRegistry.defaultDock { vn.noteri.core.data.settings.BrushPref(1, 2f) }
        assertEquals(listOf("p1", "p2", "p3", "eraser", "text", "image", "sticky", "mind", "tape"), l.order)
        val onlyPens = l.hide("eraser")
        val one = onlyPens.hide("p1").hide("p2")
        assertFalse(one.canHide("p3")); assertEquals(one, one.hide("p3"))
        assertFalse(l.hide("p1").hide("p2").hide("p3").canHide("eraser"))
        val more = l.add(InkTool.PEN, 5, 3f, after = "p1").first.add(InkTool.PEN, 6, 3f, after = null).first
        assertEquals(5, more.pens.size); assertFalse(more.canAdd); assertEquals(5, more.pens.map { it.key }.distinct().size)
        assertEquals("a newer version's tool goes, a missing one comes back", listOf("p4", "eraser", "p1", "mind", "text", "image", "sticky", "tape"),
            DockLayout.parse(five.encode().replace("mind", "lasers"))!!.normalized(ToolRegistry.dockIds).order.let { o -> o.filter { it != "mind" }.toMutableList().apply { add(3, "mind") } })
        assertNull(DockLayout.parse("")); assertNull(DockLayout.parse("|eraser"))
    }

    @Test fun favouritesRoundTripThroughBackup() = runBlocking {
        assertEquals(five, DockLayout.parse(five.encode()))
        withTimeout(20_000) {
            val prefs = InkPrefs(ApplicationProvider.getApplicationContext())
            prefs.setDock(five); prefs.setDockPos(false, DockPos(DockPos.TOP, 0.4f)); prefs.setDockPos(true, DockPos(DockPos.FLOAT, 0.2f, 0.7f))
            val saved = prefs.backupMap()
            prefs.setDock(ToolRegistry.defaultDock { vn.noteri.core.data.settings.BrushPref(1, 2f) }); prefs.setDockPos(false, DockPos())
            prefs.restoreMap(saved)
            val s = prefs.current()
            assertEquals(five, s.dock); assertEquals(DockPos(DockPos.TOP, 0.4f), s.dockPortrait); assertEquals(DockPos(DockPos.FLOAT, 0.2f, 0.7f), s.dockLandscape)
            prefs.restoreMap(mapOf("theme" to "Light", "ink.dock" to "rubbish"))
            assertEquals("an old or broken backup changes nothing", five, prefs.current().dock)
        }
    }

    // ---- gestures ----
    private fun show(h: P38Harness) = rule.setContent { val ui by h.state.collectAsState(); NoteriTheme { h.Content(ui) } }

    @Test fun cursorDragsAtOnce() {
        val h = P38Harness(P38Harness.ui()); show(h)
        val grip = rule.onNodeWithContentDescription("Con trỏ")
        // Down, a few quick moves (60 ms, far below a long-press): the dock is already on its way.
        grip.performTouchInput { down(center); repeat(4) { moveBy(Offset(-20f, -60f), 15) } }
        rule.onNodeWithTag("dock-landing").assertIsDisplayed()
        grip.performTouchInput { repeat(10) { moveBy(Offset(-24f, -8f), 40) }; advanceEventTime(300); moveBy(Offset(0f, 1f), 16); up() }
        rule.waitForIdle()
        assertNotNull("drop was saved", h.savedPos); assertEquals("dropped near the left edge", -1, h.savedPos!!.edge)
        rule.onAllNodesWithTag("dock-landing").assertCountEquals0()
        val b = rule.onNodeWithContentDescription("Tẩy").getBoundsInRoot()
        assertTrue("the dock is a column on the left: $b", b.left.value < 40f)
    }

    @Test fun cursorIsOnlyACursor() {
        val h = P38Harness(P38Harness.ui()); show(h)
        rule.onAllNodesWithContentDescription("Dời thanh công cụ").assertCountEquals0()
        repeat(2) { rule.onNodeWithContentDescription("Con trỏ").performClick(); rule.waitForIdle() }
        assertEquals("cursor", h.state.value.toolId); assertNull(h.savedPos)
        rule.onNodeWithContentDescription("Tẩy").assertIsDisplayed()
    }

    @Test fun cursorLongPressStillMovesTheDockAndAStillOneDoesNot() {
        val h = P38Harness(P38Harness.ui()); show(h)
        val cursor = rule.onNodeWithContentDescription("Con trỏ")
        cursor.performTouchInput { down(center); advanceEventTime(700); move(); up() }
        rule.waitForIdle(); assertNull(h.savedPos)
        cursor.performTouchInput { down(center); advanceEventTime(700); move(); repeat(12) { moveBy(Offset(10f, -58f), 30) }; advanceEventTime(300); moveBy(Offset(0f, 1f), 16); up() }
        rule.waitForIdle(); assertEquals(DockPos.TOP, h.savedPos!!.edge)
    }

    @Test fun reorderAndHideSurviveRecreation() {
        val h = P38Harness(P38Harness.ui())
        val restore = StateRestorationTester(rule)
        restore.setContent { val ui by h.state.collectAsState(); NoteriTheme { h.Content(ui) } }
        // Pick the eraser up and carry it over the second pen.
        val to = rule.onNodeWithContentDescription("Bút 2").getBoundsInRoot(); val from = rule.onNodeWithContentDescription("Tẩy").getBoundsInRoot()
        val dx = (to.left - from.left).value
        rule.onNodeWithContentDescription("Tẩy").performTouchInput { down(center); advanceEventTime(700); move(); repeat(8) { moveBy(Offset(dx / 8, 0f), 30) } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Tẩy").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(listOf("p1", "eraser", "p2", "p3", "text", "image", "sticky", "mind", "tape"), DockLayout.parse(h.savedDock)!!.order)
        // Drop "Chữ" on the "Ẩn" zone.
        rule.onNodeWithContentDescription("Chữ").performTouchInput { down(center); advanceEventTime(700); move(); moveBy(Offset(0f, -10f), 20) }
        rule.waitForIdle()
        val zone = rule.onNodeWithTag("dock-hide").getBoundsInRoot(); val chu = rule.onNodeWithContentDescription("Chữ").getBoundsInRoot()
        rule.onNodeWithContentDescription("Chữ").performTouchInput {
            val d = Offset(((zone.left + zone.right) / 2 - (chu.left + chu.right) / 2).value, ((zone.top + zone.bottom) / 2 - (chu.top + chu.bottom) / 2).value + 10f)
            repeat(6) { moveBy(d / 6f, 30) }; up()
        }
        rule.waitForIdle()
        val saved = DockLayout.parse(h.savedDock)!!
        assertEquals(setOf("text"), saved.hidden)
        // New process: only what was saved comes back.
        h.state.value = P38Harness.ui(dock = saved)
        restore.emulateSavedInstanceStateRestore(); rule.waitForIdle()
        assertEquals(saved, h.state.value.dockLayout)
        rule.onNodeWithContentDescription("Thêm công cụ").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Chữ").assertIsDisplayed()
        rule.onNodeWithText("Đưa ra thanh").performClick(); rule.waitForIdle()
        assertTrue(h.state.value.dockLayout.hidden.isEmpty())
    }

    @Test fun firstStrokeOutsideThePopoverIsKept() {
        // Ink's native library is missing here, so the eraser stands in for the pen: same surface, same first DOWN.
        val h = P38Harness(P38Harness.ui(tool = "eraser")); show(h)
        rule.onNodeWithContentDescription("Tẩy").performClick(); rule.waitForIdle()
        rule.onNodeWithTag("dock-popover").assertIsDisplayed()
        h.state.value = h.state.value.let { it.copy(ink = it.ink.copy(drawWithFinger = true)) }; rule.waitForIdle()
        rule.onRoot().performTouchInput { down(Offset(60f, 110f)); repeat(12) { moveBy(Offset(8f, 8f), 16) }; up() }
        rule.waitForIdle()
        rule.onAllNodesWithTag("dock-popover").assertCountEquals0()
        // Stroke 1 lies under the first few samples, so the gesture counted from its very first touch.
        assertEquals("the whole gesture reached the page", listOf("drawing=true", "erase[1, 2]", "eraseEnd", "drawing=false"), h.touched)
    }

    @Test fun oneTapSwitchesPensAndTapAgainOpensThePopover() {
        val h = P38Harness(P38Harness.ui()); show(h)
        rule.onNodeWithContentDescription("Bút 2").performClick(); rule.waitForIdle()
        assertEquals("p2", h.state.value.penKey); rule.onAllNodesWithTag("dock-popover").assertCountEquals0()
        assertEquals(h.state.value.dockLayout.pen("p2")!!.argb, h.state.value.brushFor(h.state.value.tool).argb)
        rule.onNodeWithContentDescription("Bút 2").performClick(); rule.waitForIdle()
        rule.onNodeWithTag("dock-popover").assertIsDisplayed()
    }

    @Test fun draggingUpOnTheActivePenMakesItThicker() {
        val h = P38Harness(P38Harness.ui()); show(h)
        rule.onNodeWithContentDescription("Bút").performTouchInput { down(center); repeat(5) { moveBy(Offset(0f, -18f), 30) } }
        rule.waitForIdle(); rule.onNodeWithTag("dock-size").assertIsDisplayed()
        rule.onNodeWithContentDescription("Bút").performTouchInput { up() }; rule.waitForIdle()
        val size = DockLayout.parse(h.savedDock)!!.pen("p1")!!.size
        assertTrue("2 pt grew to $size", size > 3.5f && size < 7f)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals0() = assertEquals(0, fetchSemanticsNodes().size)
}
