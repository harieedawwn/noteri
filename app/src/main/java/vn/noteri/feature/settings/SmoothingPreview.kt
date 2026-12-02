package vn.noteri.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import vn.noteri.core.design.SettingsDims
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Shapes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** The sample handwriting of the "Độ mượt nét" preview: a wavy line with hand tremor, smoothed as the setting grows. */
object SmoothingPreview {
    private const val N = 56

    /** Points in 0..1 space; [smoothing] 0 keeps the tremor, 1 is the smoothest. */
    fun points(smoothing: Float): List<Offset> {
        val raw = List(N) { i ->
            val x = i / (N - 1f)
            val tremor = (((i * 7919) % 13) - 6) / 6f * 0.09f
            Offset(x, 0.5f + 0.26f * sin(2f * PI.toFloat() * 1.7f * x) + tremor)
        }
        var cur = raw
        repeat((smoothing.coerceIn(0f, 1f) * MAX_PASSES).roundToInt()) {
            cur = cur.mapIndexed { i, p -> if (i == 0 || i == cur.lastIndex) p else Offset(p.x, (cur[i - 1].y + p.y * 2f + cur[i + 1].y) / 4f) }
        }
        return cur
    }

    /** Sum of vertical jumps between neighbours: falls as smoothing rises. */
    fun roughness(points: List<Offset>): Float = points.zipWithNext().sumOf { (a, b) -> abs(b.y - a.y).toDouble() }.toFloat()

    private const val MAX_PASSES = 10
}

@Composable
fun SmoothingCanvas(smoothing: Float, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = SettingsDims.strokePreviewHeight) {
    val pts = remember(smoothing) { SmoothingPreview.points(smoothing) }
    val paper = PaperColors.all[0]
    val line = PaperColors.lineInk
    Canvas(modifier.fillMaxWidth().height(height).clip(Shapes.field).background(paper)) {
        val step = SettingsDims.strokePreviewLine.toPx()
        var y = step; while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), Sizes.hairline.toPx()); y += step }
        val pad = SettingsDims.strokePreviewPad.toPx()
        val path = Path()
        pts.forEachIndexed { i, p ->
            val x = pad + p.x * (size.width - 2 * pad); val yy = p.y * size.height
            if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
        }
        drawPath(path, InkColors.all[0], style = Stroke(SettingsDims.strokePreviewWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
