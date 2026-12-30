package vn.noteri

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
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

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1480dp-h800dp-xhdpi")
class BrandScreenshotTest {
    @get:Rule val rule = createComposeRule()

    /** Intro key frames: splash match, name coming in, rest, contracting, fading (each a phone column). */
    @Test fun introFrames() {
        rule.setContent {
            NoteriTheme(dark = false) {
                Row(Modifier.background(Color.Gray)) {
                    listOf(0f, 200f, 500f, 800f, 960f, 1100f).forEach { t ->
                        Box(Modifier.size(240.dp, 520.dp).padding(2.dp).background(Color.White)) { IntroFrame({ t }) }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/P24_intro_frames.png")
    }

    /** Adaptive icon: background tile + foreground under circle, squircle, square masks, and the monochrome layer. */
    @Test fun iconMasks() {
        rule.setContent {
            Row(Modifier.background(Color(0xFFDDDDDD)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(CircleShape, RoundedCornerShape(30.dp), RoundedCornerShape(6.dp)).forEach { shape ->
                    Box(Modifier.size(108.dp).clip(shape)) {
                        // The launcher shows the middle 72 of the 108 units.
                        Image(painterResource(R.drawable.ic_launcher_bg), null, Modifier.requiredSize(162.dp))
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(162.dp))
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
