package vn.noteri

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.settings.SettingsActions
import vn.noteri.feature.settings.SettingsContent
import vn.noteri.feature.settings.SettingsModel
import vn.noteri.feature.settings.SettingsPage
import vn.noteri.feature.settings.ThemeMode

/** P23: settings home (light, Dịu, dark), Giao diện, Cử chỉ and Viết và vẽ pages. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P23ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun model(tone: Tone, palette: Int = 0) = SettingsModel(
        prefs = AppPrefs(theme = if (tone == Tone.Light) ThemeMode.Light else ThemeMode.Dark, dim = tone == Tone.Dim, palette = palette, hue = 150f, strength = 0.6f),
        ink = InkSettings(smoothing = 0.45f, gestureMap = "2=UNDO,3=REDO,d2=FIT"),
        widgets = 3, weekColors = listOf(3, null, 9, null, null, 1, null), todayIndex = 2, calendarLinked = true, updateAvailable = true, version = "0.23.1",
    )

    private fun shot(name: String, tone: Tone, page: SettingsPage, palette: Int = 0, fontScale: Float = 1f) {
        val m = model(tone, palette)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                NoteriTheme(dark = tone != Tone.Light, look = Palettes.look(tone, palette, 150f, 0.6f)) {
                    SettingsContent(m, SettingsActions(), onBack = {}, startPage = page)
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun homeLight() = shot("p23-home-light", Tone.Light, SettingsPage.Root)
    @Test fun homeDim() = shot("p23-home-dim", Tone.Dim, SettingsPage.Root, palette = 4)
    @Test fun homeDarkBigFont() = shot("p23-home-dark-1.3", Tone.Dark, SettingsPage.Root, palette = 1, fontScale = 1.3f)
    @Test fun lookPage() = shot("p23-look-light", Tone.Light, SettingsPage.Look, palette = 3)
    @Test fun lookPageDim() = shot("p23-look-dim", Tone.Dim, SettingsPage.Look, palette = 12)
    @Test fun gesturesPage() = shot("p23-gestures-dark", Tone.Dark, SettingsPage.Gestures)
    @Test fun writePage() = shot("p23-write-light", Tone.Light, SettingsPage.Write)
}
