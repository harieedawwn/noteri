package vn.noteri.core.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.model.Paper

/**
 * Library thumbnail (DESIGN.md): page with its real paper, radius 12, soft shadow in light mode, height follows the
 * page aspect; title (15sp semibold, 1 line), [subtitle] caption and a ⋯ button. [page] draws the page (paper + ink).
 */
@Composable
fun PageThumb(
    paper: Paper,
    title: String,
    subtitle: String,
    isPdf: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = onMore,
    page: @Composable () -> Unit = { PaperPreview(paper, Modifier.fillMaxWidth()) },
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    Column(modifier.fillMaxWidth().pressScale(onClick, onLongPress, Role.Button)) {
        Box(
            Modifier.fillMaxWidth()
                .then(if (c.isDark) Modifier else Modifier.shadow(Sizes.shadow / 2, Shapes.pageThumb, clip = false, ambientColor = c.ink, spotColor = c.ink))
                .clip(Shapes.pageThumb),
        ) {
            page()
            if (isPdf) {
                Text(
                    stringResource(R.string.tag_pdf), style = type.caption, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                        .background(Color.Black, Shapes.chip).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 2.dp)) {
                Text(title, style = type.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    hyphens = androidx.compose.ui.text.style.Hyphens.None), color = c.ink,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val more = stringResource(R.string.more)
            Box(
                Modifier.width(MORE_W).height(Sizes.touchMin).clickable(onClick = onMore).semantics { role = Role.Button; contentDescription = more },
                contentAlignment = Alignment.Center,
            ) { Icon(NoteriIcons.More, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall)) }
        }
    }
}

private val MORE_W = 28.dp
