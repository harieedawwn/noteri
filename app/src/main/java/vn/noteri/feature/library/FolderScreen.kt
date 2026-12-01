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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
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
    drag.upEnabled = folderId != null
    val parent = data.folder(folder?.parentId)
    Box(Modifier.fillMaxSize()) {
    LargeTitleGridScaffold(
        title = title, columns = columns, onBack = onBack, bottomPadding = bottomPadding, state = grid,
        gridModifier = Modifier.pinchColumns(columns, onColumns)
            .dragReorder(drag, grid, docs.map { it.id }, actions.onReorder, actions.onMoveDoc, onMoveUp = actions.onMoveUp) { id -> docs.firstOrNull { it.id == id }?.let { actions.onMenu(Target.OfDoc(it)) } },
    ) {
        if (pockets.isNotEmpty()) {
            if (docs.isNotEmpty()) full("pockets-heading") { SectionHeading(stringResource(R.string.lib_folders), null) }
            items(pockets, key = { "f-" + it.folder.id }) { f ->
                FolderPocket(f.folder.name, f.count, f.folder.colorIndex, f.peeks, { actions.onOpenFolder(f.folder.id) },
                    Modifier.dropTarget(drag, f.folder.id), onLongClick = { actions.onMenu(Target.OfFolder(f.folder)) },
                    icon = vn.noteri.core.design.FolderIcons.of(f.folder.icon))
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
    if (folderId != null && drag.dragId != null) UpHint(parent?.name, drag.overUp, Modifier.align(Alignment.TopCenter))
    }
}

/** Floating "drop here to go up one level" target shown while a doc is dragged inside a folder. */
@Composable
private fun UpHint(parentName: String?, active: Boolean, modifier: Modifier) {
    val c = NoteriTheme.colors
    val label = if (parentName == null) stringResource(R.string.drop_up_root) else stringResource(R.string.drop_up, parentName)
    Row(
        modifier.statusBarsPadding().padding(top = Space.s).background(if (active) c.accent else c.surface2, Shapes.chip)
            .padding(horizontal = Space.l, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(NoteriIcons.ArrowUp, null, tint = if (active) c.onAccent else c.ink2, modifier = Modifier.size(Sizes.iconSmall))
        Text(label, style = NoteriTheme.type.label, color = if (active) c.onAccent else c.ink2, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = Space.s))
    }
}
