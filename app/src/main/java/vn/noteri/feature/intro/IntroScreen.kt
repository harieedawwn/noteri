package vn.noteri.feature.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.design.Dimens
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.intro.LogoPaths.drawBag
import vn.noteri.feature.intro.LogoPaths.drawPaper
import kotlin.math.hypot

/** Once per process: returning from background or rotating never replays the intro. */
object IntroGate {
    @Volatile var played = false
}

/**
 * Cold-start brand intro drawn above the app. Plays the beats of [IntroTimeline], then a circular reveal that shrinks
 * toward the logo centre and uncovers the app. Tap skips to the reveal. [onDone] is called once the layer can go.
 */
@Composable
fun IntroScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = NoteriTheme.reducedMotion
    val clock = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    var tick by remember { mutableIntStateOf(0) }
    var skipped by remember { mutableIntStateOf(0) }

    LaunchedEffect(skipped) {
        if (reduced) {
            tick = IntroTimeline.TOTAL_MS
            if (skipped == 0) kotlinx.coroutines.delay(IntroTimeline.HOLD_REDUCED_MS.toLong())
            reveal.animateTo(1f, Motion.standard(Motion.SHORT_MS))
        } else {
            val from = clock.value
            if (skipped == 0) {
                clock.animateTo(IntroTimeline.TOTAL_MS.toFloat(), tween(((IntroTimeline.TOTAL_MS - from).toInt()).coerceAtLeast(1), easing = LinearEasing)) {
                    tick = value.toInt()
                }
            }
            tick = IntroTimeline.TOTAL_MS
            reveal.animateTo(1f, Motion.emphasized(IntroTimeline.REVEAL_MS))
        }
        IntroGate.played = true
        onDone()
    }

    IntroFrame(tick, reveal.value, reduced, modifier.clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null,
    ) { if (reveal.value == 0f) { skipped++ } })
}

/** One frame at time [t] ms; [reveal] 0..1 is the exit. Stateless, so screenshots can sample any moment. */
@Composable
fun IntroFrame(t: Int, reveal: Float, reduced: Boolean, modifier: Modifier = Modifier) {
    val colors = NoteriTheme.colors
    val density = LocalDensity.current
    Box(
        modifier.fillMaxSize()
            .drawWithContent {
                if (reveal <= 0f) drawContent() else if (reveal < 1f) {
                    val maxR = hypot(size.width, size.height)
                    val center = Offset(size.width / 2f, size.height * 0.46f)
                    // The visible disk shrinks toward the logo; Home shows outside it.
                    val keep = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, maxR * (1f - reveal))) }
                    val hole = Path().apply {
                        addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
                    }
                    val clipped = Path.combine(androidx.compose.ui.graphics.PathOperation.Intersect, hole, keep)
                    clipPath(clipped) { this@drawWithContent.drawContent() }
                }
            }
            .background(colors.bg),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(Dimens.introLogo).offset(y = -Dimens.introLift)) {
                val u = size.width / LogoPaths.SIZE
                scale(u, u, Offset.Zero) {
                    val ds = if (reduced) 1f else IntroTimeline.diskScale(t)
                    val da = if (reduced) 1f else IntroTimeline.diskAlpha(t)
                    scale(ds, ds, Offset(256f, 256f)) {
                        drawCircle(LogoPaths.tile, 250f, Offset(256f, 256f), alpha = da)
                    }
                    val drop = if (reduced) 0f else IntroTimeline.bagDrop(t)
                    val bs = if (reduced) 1f else IntroTimeline.bagScale(t)
                    val ba = if (reduced) 1f else IntroTimeline.bagAlpha(t)
                    translate(0f, drop) {
                        scale(bs, bs, Offset(256f, 300f)) {
                            if (ba > 0f) {
                                if (!reduced && t >= IntroTimeline.PAPER_START || reduced) drawPaper(if (reduced) 0f else 96f - IntroTimeline.paperRise(t))
                                drawBag()
                            }
                        }
                    }
                }
            }
            val wa = if (reduced) 1f else IntroTimeline.wordAlpha(t)
            val lift = if (reduced) 0f else IntroTimeline.wordLift(t)
            Text(
                stringResource(R.string.app_wordmark), style = NoteriTheme.type.display, color = colors.ink,
                modifier = Modifier.graphicsLayer { alpha = wa; translationY = lift * with(density) { Dimens.introWordLift.toPx() } },
            )
            Canvas(Modifier.width(Dimens.introUnderline).height(Dimens.introUnderlineH)) {
                val g = if (reduced) 1f else IntroTimeline.lineGrow(t)
                if (g > 0f) drawLine(LogoPaths.tile, Offset(0f, size.height / 2), Offset(size.width * g, size.height / 2), size.height, StrokeCap.Round)
            }
        }
    }
}
