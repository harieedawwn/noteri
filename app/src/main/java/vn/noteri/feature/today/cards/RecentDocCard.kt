package vn.noteri.feature.today.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.PaperPreview

/** The last opened notebook with a "Mở tiếp" action. */
@Composable
fun RecentDocCard(env: CardEnv) {
    val c = NoteriTheme.colors
    val docs by env.vm.docs.collectAsState()
    val open = LocalOpenDoc.current
    val doc = docs.filter { it.openedAt > 0 }.maxByOrNull { it.openedAt } ?: docs.maxByOrNull { it.updatedAt }
    Column(
        Modifier.fillMaxWidth().heightIn(min = Sizes.cardMinHeight).background(c.surface, Shapes.card)
            .then(if (doc != null) Modifier.clickable { open(doc.id) } else Modifier).padding(Space.l),
    ) {
        if (doc == null) {
            Text(stringResource(R.string.today_recent_empty), style = NoteriTheme.type.body, color = c.ink2)
        } else {
            PaperPreview(doc.paper, Modifier.width(Sizes.recentThumb))
            Text(doc.title, style = NoteriTheme.type.headline, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.s))
            Text(stringResource(R.string.today_recent_page, doc.lastPage + 1, doc.pageCount.coerceAtLeast(1)), style = NoteriTheme.type.caption, color = c.ink2)
            Text(stringResource(R.string.today_recent_open), style = NoteriTheme.type.label, color = c.accent, modifier = Modifier.padding(top = Space.xs))
        }
    }
}
