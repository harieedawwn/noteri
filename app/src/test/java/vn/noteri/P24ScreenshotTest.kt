package vn.noteri

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import vn.noteri.feature.library.LocalAnimatedScope
import vn.noteri.feature.library.LocalSharedScope
import vn.noteri.feature.library.docBounds

/** Container transform thumbnail ↔ page at 0/35/70/100% of the open and of a predictive back seek. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1480dp-h700dp-xhdpi")
class P24ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun openProgress() = strip(open = true, "P24_open_progress")
    @Test fun predictiveBackProgress() = strip(open = false, "P24_back_progress")

    private fun strip(open: Boolean, name: String) {
        rule.setContent {
            NoteriTheme(dark = false) {
                Row(Modifier.background(Color.Gray), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0f, 0.35f, 0.7f, 1f).forEach { f -> Box(Modifier.size(360.dp, 680.dp)) { SeekFrame(f, open) } }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SeekFrame(fraction: Float, open: Boolean) {
    val state = remember { SeekableTransitionState(!open) }
    LaunchedEffect(Unit) { state.seekTo(fraction, targetState = open) }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        rememberTransition(state).AnimatedContent(transitionSpec = { fadeIn() togetherWith fadeOut() }) { page ->
            CompositionLocalProvider(LocalSharedScope provides this@SharedTransitionLayout, LocalAnimatedScope provides this) {
                if (page) FakePage() else FakeGrid()
            }
        }
    }
}

@Composable
private fun FakeGrid() {
    val c = NoteriTheme.colors
    Column(Modifier.fillMaxSize().background(c.bg).padding(20.dp)) {
        Text("Thư viện", style = NoteriTheme.type.display, color = c.ink)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(100.dp, 140.dp).clip(RoundedCornerShape(12.dp)).background(c.line))
            Box(Modifier.size(100.dp, 140.dp).docBounds("a")) { Paper() }
            Box(Modifier.size(100.dp, 140.dp).clip(RoundedCornerShape(12.dp)).background(c.line))
        }
        Text("Ghi chép môn Lịch sử Việt Nam", style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(start = 112.dp, top = 4.dp))
    }
}

@Composable
private fun FakePage() {
    val c = NoteriTheme.colors
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Text("Ghi chép môn Lịch sử Việt Nam", style = NoteriTheme.type.headline, color = c.ink, modifier = Modifier.padding(16.dp))
        Box(Modifier.fillMaxWidth().weight(1f).docBounds("a", page = true)) { Paper() }
    }
}

@Composable
private fun Paper() {
    Column(Modifier.fillMaxSize().background(Color.White).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(30) { Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE4E8F4))) }
    }
}
