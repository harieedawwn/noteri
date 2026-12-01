package vn.noteri.core.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle

/** A page as paper: colour + pattern (DESIGN.md). Pages keep their colours in dark mode. Ink is layered on top later. */
@Composable
fun PaperPreview(paper: Paper, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val color = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)]
    Box(modifier.aspectRatio(paper.aspect)) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(color)
            drawPattern(paper, size.width)
        }
        content()
    }
}

// Pattern spacing is relative to the preview width so a thumbnail looks like the page (A4 = 210mm wide).
private fun DrawScope.drawPattern(paper: Paper, width: Float) {
    val style = paper.style
    val lineInk = PaperColors.line(paper.colorIndex)
    val gridInk = PaperColors.grid(paper.colorIndex)
    val k = paper.density.factor
    val mm = width / A4_WIDTH_MM
    val stroke = 1.dp.toPx().coerceAtMost(mm)
    when (style) {
        PaperStyle.BLANK -> Unit
        PaperStyle.LINED -> {
            val step = LINE_MM * mm * k
            var y = step * 2
            while (y < size.height) { drawLine(lineInk, Offset(0f, y), Offset(size.width, y), stroke); y += step }
        }
        PaperStyle.GRID -> {
            val step = GRID_MM * mm * k
            var y = step
            while (y < size.height) { drawLine(gridInk, Offset(0f, y), Offset(size.width, y), stroke); y += step }
            var x = step
            while (x < size.width) { drawLine(gridInk, Offset(x, 0f), Offset(x, size.height), stroke); x += step }
        }
        PaperStyle.DOTS -> {
            val step = GRID_MM * mm * k
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) { drawCircle(gridInk, stroke, Offset(x, y)); x += step }
                y += step
            }
        }
    }
}

private const val A4_WIDTH_MM = 210f
private const val LINE_MM = 8f
private const val GRID_MM = 5f
