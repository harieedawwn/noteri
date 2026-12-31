package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.NoteriTheme
import vn.noteri.nav.home.HomeScreen
import kotlin.math.abs

/** v6 P40: the dock folds into its cursor and opens from it; the calendar page stays out of the library. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
class DockFoldTest {
    @get:Rule val rule = createComposeRule()

    private val cursor get() = rule.onNodeWithContentDescription("Con trỏ")
    private val dock: DpRect get() = rule.onNodeWithTag("dock").getBoundsInRoot()
    private fun tiles() = rule.onAllNodesWithContentDescription("Tẩy").fetchSemanticsNodes().size
    private fun show(h: P38Harness) { rule.setContent { val ui by h.state.collectAsState(); NoteriTheme { h.Content(ui) } }; rule.waitForIdle() }
    private fun tap() { cursor.performClick(); rule.waitForIdle() }

    /** Carries the cursor to ([x],[y]) (dp = px here) and lets it rest there before letting go. */
    private fun carry(x: Float, y: Float) {
        val b = cursor.getBoundsInRoot()
        val d = Offset(x - (b.left + b.right).value / 2, y - (b.top + b.bottom).value / 2)
        cursor.performTouchInput { down(center); repeat(10) { moveBy(d / 10f, 40) }; advanceEventTime(300); moveBy(Offset(0f, 0.5f), 16); up() }
        rule.waitForIdle()
    }

    private fun near(what: String, a: DpRect, b: DpRect, by: Float = 1.1f) =
        assertTrue("$what: $a and $b", abs(a.left.value - b.left.value) <= by && abs(a.top.value - b.top.value) <= by)

    @Test fun tapFoldsAndUnfoldsAroundTheCursor() {
        val h = P38Harness(P38Harness.ui()); show(h)
        assertEquals("a new page starts with the full dock", 1, tiles())
        val at = cursor.getBoundsInRoot(); val full = dock
        tap()
        assertEquals("cursor", h.state.value.toolId); assertEquals("only the cursor is left", 0, tiles())
        near("the cursor stays under the finger", at, cursor.getBoundsInRoot())
        assertTrue("small: $dock", (dock.right - dock.left).value < 60f && (dock.bottom - dock.top).value < 60f)
        tap()
        assertEquals("cursor", h.state.value.toolId); assertEquals(1, tiles()); near("back where it was", full, dock); near("cursor", at, cursor.getBoundsInRoot())
        assertNull("folding saves no new place", h.savedPos)
    }

    @Test fun foldingTakesTheCursorAlsoFromAnotherTool() {
        val h = P38Harness(P38Harness.ui(tool = "pen", pos = DockPos(-1, 0.5f))); show(h)
        val at = cursor.getBoundsInRoot()
        tap(); assertEquals("cursor", h.state.value.toolId); near("standing dock", at, cursor.getBoundsInRoot())
        tap(); near("standing dock again", at, cursor.getBoundsInRoot())
    }

    @Test fun aFoldedDockIsDraggedAndOpensInsideTheScreenAtEveryEdge() {
        val h = P38Harness(P38Harness.ui()); show(h)
        val root = rule.onRoot().getBoundsInRoot()
        val places = listOf("left" to Offset(20f, 400f), "right" to Offset(345f, 700f), "top" to Offset(330f, 100f), "bottom right" to Offset(300f, 770f), "middle" to Offset(180f, 420f), "left low" to Offset(20f, 690f))
        for ((name, to) in places) {
            tap(); assertEquals(name, 0, tiles())
            carry(to.x, to.y)
            assertEquals("$name: still folded", 0, tiles())
            val lone = cursor.getBoundsInRoot()
            assertTrue("$name: $lone follows the finger", abs((lone.left + lone.right).value / 2 - to.x) < 60f && abs((lone.top + lone.bottom).value / 2 - to.y) < 60f)
            tap(); assertEquals(name, 1, tiles())
            val d = dock
            assertTrue("$name: $d inside $root", d.left >= root.left && d.top >= root.top && d.right <= root.right && d.bottom <= root.bottom)
            assertEquals("$name: the open dock is what gets saved", h.savedPos!!.vertical, d.bottom - d.top > d.right - d.left)
            // Where there is room the cursor has not moved.
            val c = cursor.getBoundsInRoot()
            if (h.savedPos!!.vertical) assertTrue("$name stays or moves up: $lone $c", c.top <= lone.top + DP) else assertTrue("$name stays or moves left: $lone $c", c.left <= lone.left + DP)
        }
    }

    @Test @Config(qualifiers = "w800dp-h1200dp-mdpi") fun withRoomTheCursorStaysPut() {
        val h = P38Harness(P38Harness.ui()); show(h)
        tap(); carry(200f, 600f)
        val lone = cursor.getBoundsInRoot()
        tap(); near("opens around it", lone, cursor.getBoundsInRoot()); assertEquals(DockPos.FLOAT, h.savedPos!!.edge)
        tap(); near("and folds back there", lone, cursor.getBoundsInRoot())
    }

    @Test fun anotherDocumentStartsOpen() {
        val h = P38Harness(P38Harness.ui()); var id by mutableStateOf("d1")
        rule.setContent { val ui by h.state.collectAsState(); NoteriTheme { h.Content(ui, id) } }
        tap(); assertEquals(0, tiles())
        id = "d2"; rule.waitForIdle()
        assertEquals(1, tiles())
    }

    @Test fun halfWayThereIsOneSmallerDockAndNoTilesOutsideIt() {
        val h = P38Harness(P38Harness.ui()); show(h)
        rule.mainClock.autoAdvance = false
        cursor.performClick(); rule.mainClock.advanceTimeBy(80)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/v6p40_fold_midway.png")
        rule.mainClock.autoAdvance = true; rule.waitForIdle(); assertEquals(0, tiles())
    }

    /** `docs/ref/v6-bug-calendar-leak.jpg`: the waiting neighbour page showed at the right edge. */
    @Test fun theWaitingCalendarDoesNotShowInTheLibrary() {
        rule.mainClock.autoAdvance = false
        var built = false
        rule.setContent { NoteriTheme { HomeScreen({}, {}, library = {}, today = { built = true; Box(Modifier.fillMaxSize().background(Color.Magenta)) }) } }
        rule.mainClock.advanceTimeBy(2_500); rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        assertTrue("the calendar is composed", built)
        val b = rule.onRoot().captureToImage().asAndroidBitmap()
        for (y in 0 until b.height step 7) for (x in b.width * 3 / 4 until b.width) {
            val p = b.getPixel(x, y)
            val pink = (p shr 16 and 0xFF) - (p shr 8 and 0xFF)
            assertTrue("calendar at $x,$y: ${Integer.toHexString(p)}", pink < 60)
        }
        assertNotEquals(0, b.width)
    }

    private companion object { val DP = androidx.compose.ui.unit.Dp(1.1f) }
}
