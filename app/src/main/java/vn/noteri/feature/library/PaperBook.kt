package vn.noteri.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import vn.noteri.core.design.CoverDims
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.PaperDims
import vn.noteri.core.design.Space
import vn.noteri.core.design.paper.PaperArt
import vn.noteri.core.design.paper.SampleInk
import vn.noteri.core.design.paper.Sheet
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

/**
 * The notebook this paper makes, as it will stand in the library: bound cover, the real ruling, a few lines of sample ink and the [title].
 * Fits inside [maxW] × [maxH]; a long page runs out of the bottom of the picture.
 */
@Composable
fun PaperBook(paper: Paper, maxW: Dp, maxH: Dp, modifier: Modifier = Modifier, title: String = "", ink: Boolean = true) {
    val long = paper.size == PaperSize.INFINITE
    val aspect = if (long) Paper().aspect else paper.aspect
    // The spine stands beside the page, so the left edge of a printed form stays readable.
    val w = minOf(maxW - CoverDims.spine, maxH * aspect) + CoverDims.spine; val h = (w - CoverDims.spine) / aspect
    if (long) Box(modifier.size(w, h).clip(OpenBottom), Alignment.TopCenter) {
        Box(Modifier.layoutTall(PaperDims.LONG_RUN)) { Face(paper, title, ink) }
    } else Box(modifier.size(w, h)) { Face(paper, title, ink) }
}

@Composable
private fun Face(paper: Paper, title: String, ink: Boolean) {
    Box(Modifier.fillMaxSize().lift(Book).clip(Book).spine().padding(start = CoverDims.spine).paperFace(paper, ink)) {
        if (title.isNotBlank()) Text(title, style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = inkOn(paper), maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(start = Space.s, end = Space.s, top = Space.s))
    }
}

private fun inkOn(paper: Paper) = if (PaperColors.isDark(paper.colorIndex)) Color.White else InkColors.all[1]

/** Colour, ruling and sample ink of the first page. [zoom] > 1 shows the top left corner that much larger. */
internal fun Modifier.paperFace(paper: Paper, ink: Boolean, zoom: Float = 1f): Modifier = drawWithCache {
    val w = size.width * zoom
    val mm = w / Sheet.WIDTH
    val h = if (zoom > 1f) w / paper.aspect else size.height
    val sample = if (ink) SampleInk.path(paper, h / mm) else null
    val notes = if (ink) SampleInk.notes(paper) else emptyList()
    val hair = if (zoom > 1f) PaperDims.stripHair.toPx() else HAIR_PX
    val pen = Stroke(maxOf(SAMPLE_MM, 1f / mm), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val color = inkOn(paper).copy(alpha = PaperDims.SAMPLE_ALPHA)
    val fill = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)]
    onDrawBehind {
        drawRect(fill)
        // Dots are the faintest print there is: this small they need more than one coat to be seen at all.
        drawIntoCanvas { for (n in 0 until if (paper.style == PaperStyle.DOTS) DOT_COATS else 1) PaperArt.draw(it.nativeCanvas, paper, w, h, hair = hair) }
        if (sample != null) scale(mm, mm, Offset.Zero) { drawPath(sample, color, style = pen) }
        for (n in notes) scale(mm, mm, Offset.Zero) {
            drawOval(color, Offset(n.x - 1.7f, n.y - 1.2f), Size(3.4f, 2.4f)); drawLine(color, Offset(n.x + 1.6f, n.y), Offset(n.x + 1.6f, n.y - 7f), 0.4f)
        }
    }
}

/** Open at the bottom only: the shadow at the sides stays. */
private val OpenBottom = GenericShape { s, _ -> moveTo(-s.width, -s.height); lineTo(s.width * 2, -s.height); lineTo(s.width * 2, s.height); lineTo(-s.width, s.height); close() }

/** Lets the page be [times] as tall as its place. */
private fun Modifier.layoutTall(times: Float) = layout { m, c ->
    val h = (c.maxHeight * times).toInt()
    val p = m.measure(c.copy(minWidth = c.maxWidth, minHeight = h, maxHeight = h))
    layout(p.width, c.maxHeight) { p.place(0, 0) }
}

private const val SAMPLE_MM = 0.62f
private const val HAIR_PX = 0.8f
private const val DOT_COATS = 4
