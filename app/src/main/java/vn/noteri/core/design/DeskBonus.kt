package vn.noteri.core.design

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import kotlin.math.PI
import kotlin.math.sin

/** The screen background: `colors.bg` plus the palette's light bonus pattern (≤ 8% contrast, static, drawn once per size). */
@Composable
fun Modifier.desk(bonus: DeskBonus = LocalDeskBonus.current): Modifier {
    val c = NoteriTheme.colors
    return this.background(c.bg).then(if (bonus == DeskBonus.None) Modifier else Modifier.deskPattern(bonus, c.ink, c.isDark))
}

/** Pattern only, over whatever is behind (used by miniature previews too). */
fun Modifier.deskPattern(bonus: DeskBonus, ink: Color, dark: Boolean): Modifier = drawWithCache {
    val line = ink.copy(alpha = Palettes.BONUS_ALPHA)
    val w = size.width; val h = size.height
    val path = if (bonus == DeskBonus.Waves) wavePath(w, h, density) else null
    onDrawBehind { drawBonus(bonus, line, w, h, density, path, dark) }
}

private val DOT_GAP = 18.dp
private val GRID_GAP = 28.dp
private val LINEN_GAP = 3.dp
private val HATCH_GAP = 14.dp
private val WAVE_GAP = 44.dp
private val WAVE_AMP = 5.dp
private val WAVE_LEN = 64.dp
private val THIN = 1.dp

private fun Dp.px(density: Float) = value * density

private fun wavePath(w: Float, h: Float, d: Float): Path {
    val p = Path(); val gap = WAVE_GAP.px(d); val amp = WAVE_AMP.px(d); val len = WAVE_LEN.px(d)
    var y = gap / 2
    while (y < h) {
        p.moveTo(0f, y)
        var x = 0f
        while (x <= w) { p.lineTo(x, y + amp * sin(2 * PI.toFloat() * x / len)); x += len / 8 }
        y += gap
    }
    return p
}

private fun DrawScope.drawBonus(b: DeskBonus, line: Color, w: Float, h: Float, d: Float, waves: Path?, dark: Boolean) {
    val thin = THIN.px(d)
    when (b) {
        DeskBonus.None -> Unit
        DeskBonus.Dots -> {
            val g = DOT_GAP.px(d); var y = g / 2
            while (y < h) { var x = g / 2; while (x < w) { drawCircle(line, thin, Offset(x, y)); x += g }; y += g }
        }
        DeskBonus.Grid -> {
            val g = GRID_GAP.px(d); var x = g; while (x < w) { drawLine(line, Offset(x, 0f), Offset(x, h), thin); x += g }
            var y = g; while (y < h) { drawLine(line, Offset(0f, y), Offset(w, y), thin); y += g }
        }
        DeskBonus.Linen -> {
            val g = LINEN_GAP.px(d); val soft = line.copy(alpha = line.alpha * 0.55f)
            var x = 0f; while (x < w) { drawLine(soft, Offset(x, 0f), Offset(x, h), thin * 0.6f); x += g }
            var y = 0f; while (y < h) { drawLine(soft, Offset(0f, y), Offset(w, y), thin * 0.6f); y += g }
        }
        DeskBonus.Hatch -> {
            val g = HATCH_GAP.px(d); var s = -h
            while (s < w) { drawLine(line, Offset(s, h), Offset(s + h, 0f), thin); s += g }
        }
        DeskBonus.Waves -> waves?.let { drawPath(it, line, style = Stroke(thin)) }
        DeskBonus.Light -> drawRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) Palettes.BONUS_ALPHA else 0.6f), Color.Transparent), endY = h * 0.45f),
        )
    }
}
