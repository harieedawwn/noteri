package vn.noteri.core.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.CoverColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes

/**
 * The library's signature object: a notebook cover with a cloth spine, an elastic band and a paper label.
 * Proportions scale with width, so the same composable serves the grid (~160dp), the "Đang viết dở" card (76dp)
 * and widgets. Put Modifier.sharedBounds("doc-<id>") on [modifier] for the open-notebook transition.
 */
@Composable
fun NotebookCover(
    color: Color,
    label: String,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val dark = NoteriTheme.colors.isDark
    BoxWithConstraints(
        modifier
            .aspectRatio(4f / 5f)
            .then(if (dark) Modifier else Modifier.shadow(6.dp, Shapes.cover, clip = false,
                ambientColor = CoverColors.labelInk.copy(alpha = 0.10f), spotColor = CoverColors.labelInk.copy(alpha = 0.14f)))
            .clip(Shapes.cover)
            .background(color),
    ) {
        val w = maxWidth
        // Spine: darker cloth strip on the left.
        Box(Modifier.fillMaxHeight().width(w * 0.075f).background(Color.Black.copy(alpha = 0.18f)))
        // Elastic band near the open edge.
        Box(
            Modifier.fillMaxHeight().width(w * 0.03f)
                .align(Alignment.TopEnd).offset(x = -(w * 0.11f))
                .background(Color.Black.copy(alpha = 0.24f)),
        )
        if (showLabel && w >= 96.dp) {
            Box(
                Modifier
                    .padding(start = w * 0.15f, end = w * 0.19f, top = w * 0.14f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(CoverColors.label)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = label,
                    style = NoteriTheme.type.caption,
                    color = CoverColors.labelInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else if (showLabel) {
            // Small covers: a blank label strip only (text would be unreadable).
            Box(
                Modifier
                    .padding(start = w * 0.22f, end = w * 0.28f, top = w * 0.18f)
                    .fillMaxWidth()
                    .aspectRatio(2.4f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(CoverColors.label),
            )
        }
    }
}
