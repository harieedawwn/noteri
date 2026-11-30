package vn.noteri

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.nav.home.HomeScreen

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HomeScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean, fontScale: Float = 1f) {
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale),
            ) { NoteriTheme(dark = dark) { HomeScreen(onSettings = {}, onSearch = {}) } }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xxhdpi") fun home360Light() = shot("home_360_light", false)
    @Test @Config(qualifiers = "w360dp-h800dp-xxhdpi") fun home360Dark() = shot("home_360_dark", true)
    @Test @Config(qualifiers = "w412dp-h915dp-xxhdpi") fun home412Light() = shot("home_412_light", false)
    @Test @Config(qualifiers = "w412dp-h915dp-xxhdpi") fun home412Dark() = shot("home_412_dark", true)
    @Test @Config(qualifiers = "w360dp-h800dp-xxhdpi") fun home360Font13() = shot("home_360_light_font13", false, 1.3f)
}
