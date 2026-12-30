package vn.noteri.core.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.CoverDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** One document in the grid: its [cover], then the name ([title] null = the cover says it all) and when, with the icon of its kind. */
@Composable
fun PageThumb(
    title: String?, subtitle: String, kind: ImageVector, onClick: () -> Unit, onMore: () -> Unit,
    modifier: Modifier = Modifier, onLongPress: (() -> Unit)? = onMore, cover: @Composable () -> Unit,
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    Column(modifier.fillMaxWidth().pressScale(onClick, onLongPress, Role.Button)) {
        cover()
        Row(Modifier.fillMaxWidth().padding(top = Space.s), verticalAlignment = if (title != null) Alignment.Top else Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(top = Space.xs / 2)) {
                if (title != null) Text(title, style = type.body.copy(fontWeight = FontWeight.SemiBold, hyphens = Hyphens.None), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                KindLine(kind, subtitle)
            }
            val more = stringResource(R.string.more)
            Box(
                Modifier.width(CoverDims.moreWidth).height(Sizes.touchMin).clickable(onClick = onMore).semantics { role = Role.Button; contentDescription = more },
                contentAlignment = Alignment.Center,
            ) { Icon(NoteriIcons.More, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall)) }
        }
    }
}

/** "[icon] Hôm qua · 3 trang" */
@Composable
fun KindLine(kind: ImageVector, text: String, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        Icon(kind, null, tint = c.ink2, modifier = Modifier.size(CoverDims.kindIcon))
        Text(text, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
