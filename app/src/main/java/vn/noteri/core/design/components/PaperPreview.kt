package vn.noteri.core.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.paper.PaperArt
import vn.noteri.core.model.Paper

/** A page as paper: colour + pattern. Pages keep their colours in dark mode. Ink is layered on top later. */
@Composable
fun PaperPreview(paper: Paper, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val color = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)]
    Box(modifier.aspectRatio(paper.aspect)) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(color)
            // Forms are lists of tiny words: a small preview shows them as they are, one pixel is the thinnest line.
            drawIntoCanvas { PaperArt.draw(it.nativeCanvas, paper, size.width, size.height, hair = if (size.width < SMALL_PX) HAIR_SMALL else 1f) }
        }
        content()
    }
}

private const val SMALL_PX = 300f
private const val HAIR_SMALL = 0.8f
