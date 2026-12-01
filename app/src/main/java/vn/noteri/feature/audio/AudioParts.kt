package vn.noteri.feature.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes

/** Play / pause / stop / record marks drawn directly (the icon set has no transport glyphs). */
enum class Glyph { Play, Pause, Stop, Record }

@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, size: Dp = Sizes.icon, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        when (glyph) {
            Glyph.Play -> drawPath(Path().apply { moveTo(w * .30f, h * .18f); lineTo(w * .82f, h * .5f); lineTo(w * .30f, h * .82f); close() }, tint)
            Glyph.Pause -> {
                drawRoundRect(tint, Offset(w * .24f, h * .18f), Size(w * .18f, h * .64f), CornerRadius(w * .05f))
                drawRoundRect(tint, Offset(w * .58f, h * .18f), Size(w * .18f, h * .64f), CornerRadius(w * .05f))
            }
            Glyph.Stop -> drawRoundRect(tint, Offset(w * .22f, h * .22f), Size(w * .56f, h * .56f), CornerRadius(w * .1f))
            Glyph.Record -> drawCircle(tint, radius = w * .3f, center = center)
        }
    }
}

/**
 * Vertical bars 10..100 %. [progress] colours the played part with [played]; [onSeek] makes it scrubbable (tap or drag).
 * Draws with plain Canvas rects: no allocation beyond the lambda, nothing animates here.
 */
@Composable
fun WaveBars(
    bars: List<Int>,
    progress: Float,
    modifier: Modifier = Modifier,
    played: Color = NoteriTheme.colors.accent,
    rest: Color = NoteriTheme.colors.line,
    onSeek: ((Float) -> Unit)? = null,
    description: String = "",
) {
    var m = modifier.fillMaxWidth().height(Sizes.tabBarHeight).semantics { contentDescription = description }
    if (onSeek != null) {
        m = m.pointerInput(onSeek) { detectTapGestures { onSeek(Waveform.fractionAt(it.x, size.width.toFloat())) } }
            .pointerInput(onSeek) { detectDragGestures { c, _ -> onSeek(Waveform.fractionAt(c.position.x, size.width.toFloat())) } }
    }
    Box(m, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(Sizes.tabBarHeight)) {
            val n = bars.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.56f
            val cut = progress.coerceIn(0f, 1f) * n
            for (i in 0 until bars.size) {
                val bh = size.height * bars[i].coerceIn(10, 100) / 100f
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(if (i < cut) played else rest, Offset(x, (size.height - bh) / 2), Size(bw, bh), CornerRadius(bw / 2))
            }
        }
    }
}

/** The recorder's live bars: [levels] 0..1 newest last. */
@Composable
fun LiveBars(levels: FloatArray, modifier: Modifier = Modifier, tint: Color = NoteriTheme.colors.accent) {
    Canvas(modifier.fillMaxWidth().height(Sizes.tabBarHeight)) {
        val n = levels.size
        val slot = size.width / n
        val bw = slot * 0.56f
        for (i in 0 until n) {
            val bh = (size.height * (0.1f + 0.9f * levels[i].coerceIn(0f, 1f))).coerceAtMost(size.height)
            drawRoundRect(tint, Offset(i * slot + (slot - bw) / 2, (size.height - bh) / 2), Size(bw, bh), CornerRadius(bw / 2))
        }
    }
}
