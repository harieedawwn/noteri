package vn.noteri.feature.library

import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FolderPocket
import vn.noteri.core.design.components.LargeTitleGridScaffold
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.library.sortedBy

/**
 * Folder screen: large title = folder name, pockets for subfolders, grid of its docs. [folderId] null = "Thư mục"
 * (all top-level folders). Pops itself when the folder was deleted.
 */
@Composable
fun FolderScreen(
    folderId: String?,
    data: LibraryData,
    sort: SortMode,
    columns: Int,
    onColumns: (Int) -> Unit,
    onBack: () -> Unit,
    actions: LibraryActions,
    bottomPadding: Dp,
    drag: DragState = remember { DragState() },
) {
    val folder = data.folder(folderId)
    LaunchedEffect(data.loaded, folder, folderId) { if (data.loaded && folderId != null && folder == null) onBack() }
    val pockets = folderUis(data, folderId)
    val docs = if (folderId == null) emptyList() else data.docs.filter { it.folderId == folderId }.sortedBy(sort)
    val title = folder?.name ?: stringResource(R.string.lib_folders)
    val grid = rememberLazyStaggeredGridState()
    val shown = drag.order(docs)
    LargeTitleGridScaffold(
        title = title, columns = columns, onBack = onBack, bottomPadding = bottomPadding, state = grid,
        gridModifier = Modifier.pinchColumns(columns, onColumns)
            .dragReorder(drag, grid, docs.map { it.id }, actions.onReorder, actions.onMoveDoc) { id -> docs.firstOrNull { it.id == id }?.let { actions.onMenu(Target.OfDoc(it)) } },
    ) {
        if (pockets.isNotEmpty()) {
            if (docs.isNotEmpty()) full("pockets-heading") { SectionHeading(stringResource(R.string.lib_folders), null) }
            items(pockets, key = { "f-" + it.folder.id }) { f ->
                FolderPocket(f.folder.name, f.count, f.folder.colorIndex, f.peeks, { actions.onOpenFolder(f.folder.id) },
                    Modifier.dropTarget(drag, f.folder.id), onLongClick = { actions.onMenu(Target.OfFolder(f.folder)) })
            }
        }
        if (docs.isNotEmpty()) {
            if (pockets.isNotEmpty()) full("docs-heading") { SectionHeading(stringResource(R.string.lib_recent), null) }
            docItems(shown, actions, drag, grid)
        }
        if (data.loaded && docs.isEmpty() && pockets.isEmpty()) {
            full("empty") {
                Text(stringResource(if (folderId == null) R.string.folders_empty else R.string.folder_empty),
                    style = NoteriTheme.type.body, color = NoteriTheme.colors.ink2, modifier = Modifier.padding(vertical = Space.l))
            }
        }
    }
}
