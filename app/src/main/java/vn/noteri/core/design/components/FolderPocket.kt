package vn.noteri.core.design.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.model.Paper

/**
 * Folder pocket (DESIGN.md): darker back panel with a tab, up to two pages of its newest docs peeking out tilted
 * −6° / +5°, front pocket in the folder colour with name and count. [peek] draws the page content (paper or thumbnail).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderPocket(
    name: String,
    count: Int,
    colorIndex: Int,
    peeks: List<Paper>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val colors = FolderColors.all[colorIndex.coerceIn(0, FolderColors.all.lastIndex)]
    val type = NoteriTheme.type
    BoxWithConstraints(
        modifier.fillMaxWidth().aspectRatio(POCKET_ASPECT).pressScale(onClick, onLongClick, Role.Button),
    ) {
        val w = maxWidth
        // Back panel with tab.
        Box(Modifier.align(Alignment.TopStart).width(w * 0.42f).height(TAB_H).background(colors.back, Shapes.folderTab))
        Box(Modifier.padding(top = TAB_H - 1.dp).fillMaxWidth().fillMaxHeight().background(colors.back, Shapes.folder))
        // Peeking pages, behind the front pocket.
        peeks.take(2).forEachIndexed { i, paper ->
            val second = i == 0
            PaperPreview(
                paper,
                Modifier.align(Alignment.TopStart).width(w * 0.46f)
                    .offset(x = w * (if (second) 0.12f else 0.40f), y = if (second) 6.dp else 10.dp)
                    .graphicsLayer { rotationZ = if (second) -6f else 5f }
                    .shadow(1.dp, Shapes.pageThumb.let { RoundedCornerShape(4.dp) })
                    .clip(RoundedCornerShape(4.dp)),
            )
        }
        // Front pocket.
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().fillMaxHeight(FRONT_FRACTION)
                .background(colors.front, Shapes.folder).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text(name, style = type.headline.copy(fontSize = type.label.fontSize * 1.2f), color = androidx.compose.ui.graphics.Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.item_count, count, count), style = type.caption,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (icon != null) androidx.compose.material3.Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = FRONT_ICON_BOTTOM, end = 10.dp).width(20.dp).height(20.dp))
    }
}

private val FRONT_ICON_BOTTOM = 10.dp
private const val POCKET_ASPECT = 148f / 124f
private const val FRONT_FRACTION = 0.56f
private val TAB_H = 14.dp
