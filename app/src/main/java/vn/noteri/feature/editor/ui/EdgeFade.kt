package vn.noteri.feature.editor.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme

/** Fades the ends that can still scroll into the chrome's own colour, so cut-off tiles read as "more this way". */
@Composable
fun Modifier.edgeFade(scroll: ScrollState, vertical: Boolean = false): Modifier {
    val solid = NoteriTheme.colors.let { it.material.compositeOver(it.materialOpaque) }
    val clear = solid.copy(alpha = 0f)
    return drawWithContent {
        drawContent()
        val n = EditorTokens.edgeFade.toPx()
        val len = if (vertical) size.height else size.width
        fun fade(from: Float, to: Float, at: Float) {
            val b = if (vertical) Brush.verticalGradient(listOf(clear, solid), from, to) else Brush.horizontalGradient(listOf(clear, solid), from, to)
            drawRect(b, if (vertical) Offset(0f, at) else Offset(at, 0f), if (vertical) Size(size.width, n) else Size(n, size.height))
        }
        if (scroll.canScrollBackward) fade(n, 0f, 0f)
        if (scroll.canScrollForward) fade(len - n, len, len - n)
    }
}
