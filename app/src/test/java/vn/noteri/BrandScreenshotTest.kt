package vn.noteri

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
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
import vn.noteri.feature.intro.IntroFrame
import vn.noteri.feature.intro.IntroTimeline

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class BrandScreenshotTest {
    @get:Rule val rule = createComposeRule()

    /** Key frames t=0, 600, 1200, end side by side (each cell is a scaled-down phone column). */
    @Test fun introFrames() {
        rule.setContent {
            NoteriTheme(dark = false) {
                Row(Modifier.background(Color.Gray)) {
                    listOf(0, 600, 1200, IntroTimeline.TOTAL_MS).forEach { t ->
                        Box(Modifier.width(360.dp).size(360.dp, 560.dp).padding(2.dp)) { IntroFrame(t, 0f, false) }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/P12_intro_frames.png")
    }

    @Test fun introFrameDark() {
        rule.setContent { NoteriTheme(dark = true) { Box(Modifier.size(360.dp, 640.dp)) { IntroFrame(IntroTimeline.TOTAL_MS, 0f, false) } } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/P12_intro_end_dark.png")
    }

    /** Adaptive icon: background tile + foreground under circle, squircle, square masks, and the monochrome layer. */
    @Test fun iconMasks() {
        rule.setContent {
            Row(Modifier.background(Color(0xFFDDDDDD)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(CircleShape, RoundedCornerShape(30.dp), RoundedCornerShape(6.dp)).forEach { shape ->
                    Box(Modifier.size(108.dp).clip(shape).background(Color(0xFF2F4FD0))) {
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(108.dp))
                    }
                }
                Box(Modifier.size(108.dp).clip(CircleShape).background(Color(0xFFBFC8F0))) {
                    Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.size(108.dp))
                }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/P12_icon_masks.png")
    }
}
