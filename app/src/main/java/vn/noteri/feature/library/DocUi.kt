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

/** How long ago something happened, bucketed for "Vừa xong / 5 phút trước / 3 giờ trước / 2 ngày trước / date". */
enum class RelUnit { NOW, MINUTES, HOURS, DAYS, DATE }
class RelTime(val unit: RelUnit, val n: Int)

fun relativeTime(deltaMs: Long): RelTime {
    val min = deltaMs / 60_000
    return when {
        deltaMs < 60_000 -> RelTime(RelUnit.NOW, 0)   // also covers a clock a little in the future
        min < 60 -> RelTime(RelUnit.MINUTES, min.toInt())
        min < 24 * 60 -> RelTime(RelUnit.HOURS, (min / 60).toInt())
        min < 7 * 24 * 60 -> RelTime(RelUnit.DAYS, (min / (24 * 60)).toInt())
        else -> RelTime(RelUnit.DATE, 0)
    }
}

/** "5 phút trước · 12 trang"; older than a week shows the vi-VN date "21/11/2026 · 12 trang". */
@Composable
fun docSubtitle(doc: Doc): String {
    val pages = stringResource(R.string.pages_count, doc.pageCount)
    val rel = relativeTime(System.currentTimeMillis() - doc.updatedAt)
    val `when` = when (rel.unit) {
        RelUnit.NOW -> stringResource(R.string.time_now)
        RelUnit.MINUTES -> stringResource(R.string.time_minutes, rel.n)
        RelUnit.HOURS -> stringResource(R.string.time_hours, rel.n)
        RelUnit.DAYS -> stringResource(R.string.time_days, rel.n)
        RelUnit.DATE -> remember(doc.updatedAt) { DATE.format(Instant.ofEpochMilli(doc.updatedAt).atZone(ZoneId.systemDefault())) }
    }
    return "$`when` · $pages"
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
