package vn.noteri.feature.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import vn.noteri.R
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme

/** Once per process: returning from background or rotating never replays the intro. */
object IntroGate {
    @Volatile var played = false
}

/**
 * Cold-start brand intro drawn above the app (docs/spec/v3/motion.md). Frame 0 matches the system splash; the blue then
 * contracts into the icon tile while the app shows behind. [reveal] (0..1) drives the Library's scale/fade behind the
 * intro and is written from the animation, read only in graphicsLayer: no recomposition per frame. Tap skips ahead.
 */
@Composable
fun IntroScreen(onDone: () -> Unit, reveal: MutableFloatState? = null, modifier: Modifier = Modifier, ready: suspend () -> Unit = {}) {
    val reduced = NoteriTheme.reducedMotion
    val clock = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    var skips by remember { mutableIntStateOf(0) }

    LaunchedEffect(skips) {
        // Frame 0 equals the system splash: hold it while the library behind composes, so the motion itself never stutters.
        if (skips == 0) { ready(); repeat(SETTLE_FRAMES) { withFrameNanos { } } }
        if (reduced) {
            fade.animateTo(0f, tween(IntroTimeline.REDUCED_FADE_MS, easing = Motion.standard)) { reveal?.floatValue = 1f - value }
        } else {
            val total = IntroTimeline.TOTAL_MS.toFloat()
            if (skips > 0) clock.snapTo(IntroTimeline.skipTarget(clock.value))
            val left = (total - clock.value).toInt().coerceAtLeast(1)
            clock.animateTo(total, tween(left, easing = LinearEasing)) { reveal?.floatValue = IntroTimeline.reveal(value) }
        }
        reveal?.floatValue = 1f
        IntroGate.played = true
        onDone()
    }

    IntroFrame(
        time = { clock.value },
        modifier = modifier
            .graphicsLayer { alpha = fade.value }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (!reduced && clock.value < IntroTimeline.CONTRACT_START) skips++
            },
    )
}

private const val SETTLE_FRAMES = 3

/** Stateless frame at [time] ms, so screenshots can sample any moment. Time is read only in the layer/draw phase. */
@Composable
fun IntroFrame(time: () -> Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = NoteriTheme.type.display.copy(color = Color.White)
    val text = stringResource(R.string.app_wordmark)
    val word = remember(text, style, measurer) { measurer.measure(text, style) }
    val clip = remember { Path() }
    val mark = androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground)
    val tile = androidx.compose.ui.res.colorResource(R.color.icon_bg)
    Spacer(
        modifier.fillMaxSize()
            .graphicsLayer {
                val t = time()
                alpha = IntroTimeline.tileAlpha(t)
                val s = IntroTimeline.tileScale(t)
                scaleX = s; scaleY = s
            }
            .drawBehind { drawIntro(time(), mark, word, tile, clip) },
    )
}
