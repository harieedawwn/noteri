package vn.noteri.feature.library

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.components.PageThumb
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.feature.library.thumbs.LocalThumbnails
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val VI = Locale.forLanguageTag("vi-VN")
private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", VI)

/** "21/11/2026 · 12 trang" (vi-VN date). */
@Composable
fun docSubtitle(doc: Doc): String {
    val pages = stringResource(R.string.pages_count, doc.pageCount)
    val date = remember(doc.updatedAt) { DATE.format(Instant.ofEpochMilli(doc.updatedAt).atZone(ZoneId.systemDefault())) }
    return "$date · $pages"
}

@Composable
fun displayTitle(doc: Doc): String =
    doc.title.ifBlank { stringResource(if (doc.kind == DocKind.NOTE) R.string.note_untitled else R.string.doc_untitled) }

/** One library cell: thumbnail from the active ThumbnailProvider, shared-element key `doc-<id>`. */
@Composable
fun DocCell(doc: Doc, onOpen: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val thumbs = LocalThumbnails.current
    PageThumb(
        paper = doc.paper, title = displayTitle(doc), subtitle = docSubtitle(doc), isPdf = doc.kind == DocKind.PDF,
        onClick = onOpen, onMore = onMore, modifier = modifier, onLongPress = null,
        page = { thumbs.Thumbnail(doc, Modifier.docBounds(doc.id).fillMaxWidth()) },
    )
}
