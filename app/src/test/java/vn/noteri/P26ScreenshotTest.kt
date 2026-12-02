package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.feature.library.CreateTiles
import vn.noteri.feature.library.NewFolderBody
import androidx.compose.ui.graphics.toArgb

/** P26: the redesigned "Tạo mới" sheet and the new-folder sheet, 360dp, light/dark, font 1.3. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h900dp-xhdpi")
class P26ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun createLight() = shot("P26_create_light", dark = false, font = 1f) { CreateTiles({}, {}, {}, {}, {}, {}) }
    @Test fun createDarkFont13() = shot("P26_create_dark_font13", dark = true, font = 1.3f) { CreateTiles({}, {}, {}, {}, {}, {}) }
    @Test fun newFolderLight() = shot("P26_new_folder_light", dark = false, font = 1f) {
        NewFolderBody(2, { _, _, _ -> }, initialName = "Ôn thi THPT Quốc gia — Ngữ văn, Lịch sử và Địa lý")
    }
    @Test fun newFolderDark() = shot("P26_new_folder_dark", dark = true, font = 1.3f) { NewFolderBody(7, { _, _, _ -> }) }

    @Test fun newFolderCustom() = shot("P26_new_folder_custom", dark = false, font = 1.3f) {
        NewFolderBody(vn.noteri.core.design.FolderColors.customs[14].toArgb(), { _, _, _ -> }, initialName = "Hoá hữu cơ")
    }

    private fun shot(name: String, dark: Boolean, font: Float, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, font)) {
                NoteriTheme(dark = dark) {
                    Box(Modifier.background(NoteriTheme.colors.surface).padding(Space.screen)) { content() }
                }
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}
