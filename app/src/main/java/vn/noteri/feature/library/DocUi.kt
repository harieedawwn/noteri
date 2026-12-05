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

/** "16 phút", "5 giờ", "Hôm qua", "21/10", plus "· 3 trang" only when there is more than one page. */
@Composable
fun docSubtitle(doc: Doc): String {
    val t = shortTime(System.currentTimeMillis(), doc.updatedAt)
    val `when` = when (t.unit) {
        ShortUnit.NOW -> stringResource(R.string.time_now)
        ShortUnit.MINUTES -> stringResource(R.string.time_short_minutes, t.n)
        ShortUnit.HOURS -> stringResource(R.string.time_short_hours, t.n)
        ShortUnit.YESTERDAY -> stringResource(R.string.time_yesterday)
        ShortUnit.DATE -> shortDate(t.date!!)
    }
    return if (doc.pageCount > 1) "$`when` · ${stringResource(R.string.pages_count, doc.pageCount)}" else `when`
}

/** Untitled pages show "Ghi chú 2/12, 14:39" (creation time) until handwriting titles arrive (P25). */
@Composable
fun displayTitle(doc: Doc): String =
    doc.title.ifBlank { stringResource(R.string.untitled_stamp, remember(doc.createdAt) { untitledStamp(doc.createdAt) }) }

/** One library cell: thumbnail from the active ThumbnailProvider, shared-element key `doc-<id>`. */
@Composable
/** [onLongPress] is null where a grid-level drag gesture owns the long-press (library, folders); Search passes the menu. */
fun DocCell(doc: Doc, onOpen: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier, onLongPress: (() -> Unit)? = null) {
    val thumbs = LocalThumbnails.current
    PageThumb(
        paper = doc.paper, title = displayTitle(doc), subtitle = docSubtitle(doc), isPdf = doc.kind == DocKind.PDF,
        onClick = onOpen, onMore = onMore, modifier = modifier, onLongPress = onLongPress,
        page = { thumbs.Thumbnail(doc, Modifier.docBounds(doc.id).fillMaxWidth()) },
    )
}
