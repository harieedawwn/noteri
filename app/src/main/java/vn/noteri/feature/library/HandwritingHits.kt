package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Doc
import vn.noteri.feature.recognize.TextHit

/** What the search screen needs from handwriting recognition (kept as plain callbacks so previews and tests can fake it). */
class HandwritingSearch(
    val enabled: Boolean = false,
    /** Recognition was never asked about: the screen offers a "Bật" row that opens the consent sheet. */
    val canOffer: Boolean = false,
    val search: suspend (String) -> List<TextHit> = { emptyList() },
    val onOffer: () -> Unit = {},
    val onOpenPage: (docId: String, page: Int) -> Unit = { _, _ -> },
    /** Search in the typed text documents; works whether or not handwriting is read. */
    val searchTexts: suspend (String) -> List<TextHit> = { emptyList() },
) {
    companion object { val Off = HandwritingSearch() }
}

/** Hits grouped for display: the doc each hit belongs to, in doc order; hits of deleted docs are dropped. */
fun hitDocs(hits: List<TextHit>, docs: List<Doc>): List<Pair<Doc, TextHit>> {
    val byId = docs.associateBy { it.id }
    return hits.mapNotNull { h -> byId[h.docId]?.let { it to h } }
}

@Composable
fun HandwritingHitRow(doc: Doc, hit: TextHit, onClick: () -> Unit, modifier: Modifier = Modifier, page: Boolean = true) {
    val c = NoteriTheme.colors
    Column(
        modifier.fillMaxWidth().background(c.surface, Shapes.card).clickable(onClick = onClick).padding(Space.l),
    ) {
        Text(displayTitle(doc), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (page) Text(stringResource(R.string.search_hit_page, hit.pageIndex + 1), style = NoteriTheme.type.caption, color = c.accent, modifier = Modifier.padding(top = Space.xs))
        Text(hit.snippet, style = NoteriTheme.type.body, color = c.ink2, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.xs))
    }
}

@Composable
fun HandwritingOfferRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Text(
        stringResource(R.string.recog_banner), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
        modifier = modifier.fillMaxWidth().background(c.surface, Shapes.card).clickable(onClick = onClick).padding(Space.l),
    )
}
