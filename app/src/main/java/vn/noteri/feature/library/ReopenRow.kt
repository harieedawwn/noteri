package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Doc

/** The (up to) five notes opened most recently, newest first; a note that was only created counts as not opened. */
fun reopenDocs(docs: List<Doc>, max: Int = 5): List<Doc> =
    docs.filter { it.openedAt > it.createdAt }.sortedByDescending { it.openedAt }.take(max)

/** "Mở lại": one tap returns to the exact page and zoom (see ViewMemory). No thumbnails, so no shared-element key clash with the grid below. */
@Composable
fun ReopenRow(docs: List<Doc>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space.gridH), contentPadding = PaddingValues(horizontal = Space.screen)) {
        items(docs, key = { "reopen-" + it.id }) { d ->
            Column(
                Modifier.width(Sizes.folderPocketWidth).heightIn(min = Sizes.touch + Space.xl).background(c.surface, Shapes.card)
                    .clickable { onOpen(d.id) }.padding(Space.m),
            ) {
                Text(displayTitle(d), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (d.kind == vn.noteri.core.model.DocKind.TEXT) stringResource(R.string.create_text) else stringResource(R.string.reopen_page, d.lastPage + 1, d.pageCount.coerceAtLeast(1)), style = NoteriTheme.type.caption, color = c.accent,
                    modifier = Modifier.padding(top = Space.xs))
            }
        }
    }
}
