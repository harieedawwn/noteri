package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.CreateDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.feature.library.CreateIcons
import vn.noteri.feature.library.CreateTiles
import vn.noteri.feature.library.NoteriSheet

/** P41: the create menu in every look and shape (beside docs/ref/v6-create-menu.jpg). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-port-xxhdpi")
class P41CreateTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, tone: Tone = Tone.Light, font: Float = 1f) {
        CreateIcons.load(ApplicationProvider.getApplicationContext())
        rule.setContent {
            NoteriTheme(dark = tone != Tone.Light, look = Palettes.look(tone, 0, 150f, 0.6f)) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(androidx.compose.ui.platform.LocalDensity.current.density, font),
                ) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) { Menu() } }
            }
        }
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/p41_$name.png")
    }

    @Composable private fun Menu() = NoteriSheet({}, pad = CreateDims.pad) { CreateTiles({}, {}, {}, {}, {}, {}) }

    @Test fun light() = shot("1_light")
    @Test fun dim() = shot("2_dim", Tone.Dim)
    @Test fun dark() = shot("3_dark", Tone.Dark)
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun land() = shot("4_land")
    @Test @Config(qualifiers = "w820dp-h1180dp-port-xhdpi") fun tablet() = shot("5_tablet", Tone.Dim)
    @Test fun font13() = shot("6_font13", font = 1.3f)
    @Test @Config(qualifiers = "w360dp-h740dp-port-xxhdpi") fun narrow() = shot("7_narrow", Tone.Dark, 1.3f)
}
