package vn.noteri.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.components.FolderPocket
import vn.noteri.feature.library.thumbs.LocalThumbnails

/** "2 thư mục, 12 trang" / "7 trang" / "3 thư mục" / "Chưa có gì". */
@Composable
fun folderMeta(f: FolderUi): String {
    val subs = if (f.subCount > 0) stringResource(R.string.folder_meta_subs, f.subCount) else null
    val pages = if (f.pageTotal > 0) stringResource(R.string.pages_count, f.pageTotal) else null
    return when {
        subs != null && pages != null -> stringResource(R.string.folder_meta_both, subs, pages)
        subs != null -> subs
        pages != null -> pages
        else -> stringResource(R.string.folder_meta_empty)
    }
}

/** A library folder: the shared pocket with real page thumbnails of its newest docs. */
@Composable
fun FolderCell(f: FolderUi, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    val thumbs = LocalThumbnails.current
    FolderPocket(
        name = f.folder.name, meta = folderMeta(f), colorIndex = f.folder.colorIndex, subColors = f.subColors,
        peekCount = f.peekDocs.size, onClick = onClick, modifier = modifier, onLongClick = onLongClick,
        icon = FolderIcons.of(f.folder.icon),
    ) { i, m -> thumbs.Thumbnail(f.peekDocs[i], m) }
}
