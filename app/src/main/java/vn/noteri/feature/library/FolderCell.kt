package vn.noteri.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.components.FolderPocket
import vn.noteri.feature.library.thumbs.LocalThumbnails

/** A library folder: the shared pocket with real page thumbnails of its newest docs. */
@Composable
fun FolderCell(f: FolderUi, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    val thumbs = LocalThumbnails.current
    FolderPocket(
        name = f.folder.name, colorIndex = f.folder.colorIndex, subColors = f.subColors,
        peekCount = if (vn.noteri.core.design.LocalUiPrefs.current.folderPages) f.peekDocs.size else 0, onClick = onClick, modifier = modifier, onLongClick = onLongClick,
        icon = FolderIcons.of(f.folder.icon),
    ) { i, m -> thumbs.Thumbnail(f.peekDocs[i], m) }
}
