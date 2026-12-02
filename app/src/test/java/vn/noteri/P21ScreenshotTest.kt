package vn.noteri

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.audio.HoldBarContent
import vn.noteri.feature.audio.NameStep
import vn.noteri.feature.audio.RecGesture

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h400dp-xxhdpi")
class P21ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { Column(Modifier.padding(20.dp)) { content() } } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val live = FloatArray(32) { (it % 7) / 7f }

    @Test fun holding() = shot("p21-holding") { HoldBarContent(RecGesture.Zone.None, 83_000, live) }
    @Test fun holdingCancelZoneDark() = shot("p21-holding-cancel-dark", dark = true) { HoldBarContent(RecGesture.Zone.Cancel, 1_000, live) }
    @Test fun naming() = shot("p21-naming") { NameStep("Ghi âm 2/12, 14:39 — Buổi học Ngữ văn về “Chiếc thuyền ngoài xa”", 125_000, false, {}, {}, {}) }
}
