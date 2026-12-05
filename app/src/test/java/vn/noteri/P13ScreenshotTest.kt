package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.calibrate.CalibrateContent
import vn.noteri.feature.library.FolderCell
import vn.noteri.feature.library.FolderUi
import vn.noteri.feature.settings.SettingsPage
import vn.noteri.feature.settings.SettingsScreen

/** P13 screenshots: folder pockets in every state, settings sub-screens, calibration v2. (Root settings: P02ScreenshotTest.) */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P13ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) { content() } }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun doc(i: Int, title: String, style: PaperStyle, color: Int) =
        Doc("d$i", null, DocKind.NOTEBOOK, title, Paper(style, colorIndex = color), 3, 0, 0, 0, 0, 0)

    private fun ui(i: Int, name: String, color: Int, subs: List<Int>, pages: Int, peeks: List<Doc>) =
        FolderUi(Folder("f$i", null, name, color, i.toLong(), 0, 0), subs.take(2), subs.size, pages, peeks)

    @Composable
    private fun FolderStates() {
        val a = doc(1, "Đạo hàm\nsin²x + cos²x", PaperStyle.LINED, 0)
        val b = doc(2, "Fe + HCl\npH = 7", PaperStyle.GRID, 3)
        val c = doc(3, "Dàn ý bài 3", PaperStyle.LINED, 1)
        val cells = listOf(
            ui(0, "Giải tích 1 — Đạo hàm riêng và tích phân bội", 0, listOf(1, 2), 12, listOf(a, b)),
            ui(1, "Hoá học", 1, emptyList(), 7, listOf(b, a)),
            ui(2, "Vật lý đại cương", 2, listOf(5, 3, 4), 0, emptyList()),
            ui(3, "Ngữ văn", 3, listOf(7), 4, listOf(c)),
            ui(4, "Sách và tài liệu tham khảo", 4, emptyList(), 2, listOf(c)),
            ui(5, "Trống", 6, emptyList(), 0, emptyList()),
        )
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            cells.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { FolderCell(it, {}, Modifier.weight(1f)) }
                }
            }
        }
    }

    @Test fun folders360Light() = shot("p13_folders_360_light", false) { FolderStates() }
    @Test fun folders360DarkFont13() = shot("p13_folders_360_dark_font13", true, 1.3f) { FolderStates() }

    @Test fun settingsWriteLight() = shot("p13_settings_write_light", false) {
        SettingsScreen(onBack = {}, onPermissions = {}, startPage = SettingsPage.Write)
    }
    @Test fun settingsLookDark() = shot("p13_settings_look_dark", true) {
        SettingsScreen(onBack = {}, onPermissions = {}, startPage = SettingsPage.Look)
    }

    @Test fun calibrateFineLight() = shot("p13_calibrate_fine_light", false) {
        CalibrateContent(PenOffset().nudged(3.5f, -6f), PenOffset.Identity, {}, { _, _ -> }, startStep = 1)
    }
    @Test fun calibrateTapDark() = shot("p13_calibrate_tap_dark", true) {
        CalibrateContent(PenOffset.Identity, PenOffset.Identity, {}, { _, _ -> }, preset = listOf(Offset(9f, -12f), Offset(7f, -14f)))
    }
}
