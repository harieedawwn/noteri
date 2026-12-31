package vn.noteri

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.LeanSample
import vn.noteri.core.model.OffsetSample
import vn.noteri.core.model.PenGrips
import vn.noteri.core.model.PenOffset
import vn.noteri.core.model.TiltTerm
import vn.noteri.feature.calibrate.CalibrateContent
import vn.noteri.feature.calibrate.LeanSession
import vn.noteri.feature.editor.tools.ToolRegistry

/** P38: the dock at every edge and floating, being dragged, a lifted tile, the popovers, "Canh nhanh". */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class P38ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, h: P38Harness = P38Harness(P38Harness.ui()), act: () -> Unit = {}) {
        rule.setContent { val ui by h.state.collectAsState(); NoteriTheme(dark = dark) { h.Content(ui) } }
        rule.waitForIdle(); act(); rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p38_$name.png")
    }

    private fun at(edge: Int, frac: Float = 0.5f, y: Float = 0.4f, tool: String = "pen") = P38Harness(P38Harness.ui(DockPos(edge, frac, y), tool))
    private fun tap(what: String) { rule.onNodeWithContentDescription(what).performClick() }
    private val grip = "Con trỏ"
    private fun drag(steps: List<Offset>) = rule.onNodeWithContentDescription(grip).performTouchInput { down(center); for (s in steps) moveBy(s, 40) }
    private fun lift(what: String, by: Offset) = rule.onNodeWithContentDescription(what).performTouchInput { down(center); advanceEventTime(700); move(); repeat(4) { moveBy(by / 4f, 30) } }

    @Test fun bottom() = shot("1_bottom")
    @Test fun topDark() = shot("2_top_dark", dark = true, h = at(DockPos.TOP))
    @Test fun largeDock() {
        val h = P38Harness(P38Harness.ui())
        rule.setContent { val ui by h.state.collectAsState(); NoteriTheme(dark = false) { androidx.compose.runtime.CompositionLocalProvider(vn.noteri.core.design.LocalUiPrefs provides vn.noteri.core.design.UiPrefs(dockSize = 2)) { h.Content(ui) } } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p38_21_large_dock.png")
    }
    @Test fun left() = shot("3_left", h = at(-1))
    @Test fun rightDark() = shot("4_right_dark", dark = true, h = at(1))
    @Test fun floating() = shot("5_float", h = at(DockPos.FLOAT))
    @Test fun dragging() = shot("6_drag") { drag(listOf(Offset(-40f, -60f), Offset(-300f, -500f), Offset(-240f, -100f))) }
    @Test fun lifted() = shot("7_reorder") { lift("Tẩy", Offset(-150f, -20f)) }
    @Test fun hiding() = shot("8_hide_dark", dark = true) { lift("Chữ", Offset(-170f, -130f)) }
    @Test fun popover() = shot("9_popover") { tap("Bút") }
    @Test fun popoverLeftDark() = shot("10_popover_left_dark", dark = true, h = at(-1)) { tap("Bút") }
    @Test fun more() = shot("11_more", h = P38Harness(P38Harness.ui(dock = ToolRegistry.defaultDock { BrushPref(-14342861, 2f) }.hide("text").hide("mind")))) { tap("Thêm công cụ") }
    @Test fun size() = shot("12_size") { rule.onNodeWithContentDescription("Bút").performTouchInput { down(center); repeat(4) { moveBy(Offset(0f, -40f), 30) } } }
    @Test fun quickAim() = shot("13_aim") { tap("Bút"); rule.waitForIdle(); rule.onNodeWithText("Hiệu chỉnh nhanh").performClick() }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun landscapeLeft() = shot("14_land_left", h = at(-1)) { tap("Bút") }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun landscapeBottomDark() = shot("15_land_bottom_dark", dark = true, h = at(0)) { tap("Tẩy"); rule.waitForIdle(); tap("Tẩy") }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun landscapeFloat() = shot("16_land_float", h = at(DockPos.FLOAT, 0.4f, 0.5f))

    private fun calibrate(name: String, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { content() } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p38_$name.png")
    }

    private val tilted = PenOffset(1f, 0f, 9f, 0f, 1f, -14f, true, TiltTerm(20f, -8f, 0.4f, 0.4f, 16f))
    private fun session(done: Int) = List(5) { LeanSample(OffsetSample(100f * it, 90f * it * it, 100f * it, 90f * it * it), -0.4f, -0.5f) }.let { five ->
        LeanSession(PenOffset(enabled = true), five, 16f).apply { listOf(0.8f to 0f, -0.8f to 0f, 0f to -0.8f).take(done).forEach { (x, y) -> tap(LeanSample(OffsetSample(1f, 1f, 1f, 1f), x, y)) } }
    }

    @Test fun leanLeft() = calibrate("17_cal_lean", false) {
        CalibrateContent(PenOffset(enabled = true).nudged(4f, 4f), PenOffset.Identity, {}, { _, _ -> }, startStep = 0, ink = InkSettings(), startStylus = true, leanPreset = session(0) to Offset(0.2f, 0.5f)) }
    @Test fun leanTowardDark() = calibrate("18_cal_lean_dark", true) {
        CalibrateContent(PenOffset(enabled = true).nudged(4f, 4f), PenOffset.Identity, {}, { _, _ -> }, startStep = 0, ink = InkSettings(), startStylus = true, leanPreset = session(2) to Offset(0.1f, 0.9f)) }
    @Test fun tiltSwitch() = calibrate("19_cal_tilt", false) {
        CalibrateContent(tilted, PenOffset.Identity, {}, { _, _ -> }, startStep = 1, ink = InkSettings(), startStylus = true) }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun missingLandscape() = calibrate("20_cal_missing_land", false) {
        CalibrateContent(PenOffset(enabled = true).nudged(4f, 4f), PenOffset.Identity, {}, { _, _ -> }, startStylus = true, ink = InkSettings(rotation = 1, stylusGrips = PenGrips().with(0, tilted))) }
}
