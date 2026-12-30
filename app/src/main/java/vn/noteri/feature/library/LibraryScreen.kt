package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.remember
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.deskField
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FilterChips
import vn.noteri.core.design.components.LargeTitleGridScaffold
import vn.noteri.core.design.components.bleed
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter

/** Callbacks shared by the library, folder and search screens. */
class LibraryActions(
    val onOpenDoc: (String) -> Unit,
    val onOpenFolder: (String?) -> Unit,
    val onMenu: (Target) -> Unit,
    val onReorder: (List<String>) -> Unit = {},
    val onMoveDoc: (String, String) -> Unit = { _, _ -> },
    val onMoveUp: (String) -> Unit = {},
    val onReorderFolders: (List<String>) -> Unit = {},
    val onMoveFolder: (String, String) -> Unit = { _, _ -> },
    val onMoveFolderUp: (String) -> Unit = {},
) {
    /** The drop meanings for one screen; [up] = there is a level above. */
    internal fun drops(docs: List<Doc>, folders: List<FolderUi>, up: Boolean) = DropActions(
        onReorder, onReorderFolders, onMoveDoc, onMoveFolder, onMoveUp.takeIf { up }, onMoveFolderUp.takeIf { up },
        onDocMenu = { id -> docs.firstOrNull { it.id == id }?.let { onMenu(Target.OfDoc(it)) } },
        onFolderMenu = { id -> folders.firstOrNull { it.folder.id == id }?.let { onMenu(Target.OfFolder(it.folder)) } },
    )
}

/** Thư viện tab: search field, "Thư mục ›" shelf, "Gần đây" chips + staggered grid (DESIGN.md "Screens"). */
@Composable
fun LibraryScreen(
    data: LibraryData,
    recent: List<Doc>,
    filter: DocFilter,
    columns: Int,
    onFilter: (DocFilter) -> Unit,
    onColumns: (Int) -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    actions: LibraryActions,
    bottomPadding: Dp,
    drag: DragState = remember { DragState() },
    showRecent: Boolean = false,
    look: LibraryLook = LibraryLook(),
) {
    val c = NoteriTheme.colors
    val pockets = remember(data) { folderUis(data, null) }
    val reopen = remember(data.docs) { reopenDocs(data.docs) }
    val mixed = remember(data.docs) { data.docs.mapTo(HashSet()) { it.kind }.size > 1 } || filter != DocFilter.ALL
    val ids = remember(recent) { recent.map { it.id } }
    val chips = listOf(
        DocFilter.ALL to stringResource(R.string.filter_all), DocFilter.NOTEBOOK to stringResource(R.string.filter_pages),
        DocFilter.PDF to stringResource(R.string.filter_pdf), DocFilter.NOTE to stringResource(R.string.filter_notes),
    )
    val grid = rememberLazyStaggeredGridState()
    val shelf = rememberLazyListState()
    val slots = rememberSlots(grid, shelf)
    val shown = drag.order(recent)
    val shownPockets = drag.orderFolders(pockets)
    val folderIds = remember(pockets) { pockets.map { it.folder.id } }
    LargeTitleGridScaffold(
        title = stringResource(R.string.tab_library), columns = columns, onGear = onSettings, bottomPadding = bottomPadding,
        state = grid,
        gridModifier = Modifier.pinchColumns(columns, onColumns)
            .dragReorder(drag, grid, slots, ids, folderIds, actions.drops(recent, pockets, up = false), shelf),
    ) {
        full("search") {
            Row(
                Modifier.fillMaxWidth().height(Sizes.searchField).background(deskField(), Shapes.field).clickable(onClick = onSearch)
                    .padding(horizontal = Space.m).semantics { role = Role.Button },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
                Text(stringResource(R.string.search_hint), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(start = Space.s))
            }
        }
        if (pockets.isNotEmpty()) {
            full("folders-heading") { FoldHeading(stringResource(R.string.lib_folders), look.open(LibrarySection.FOLDERS), { look.onFold(LibrarySection.FOLDERS) }) {
                HeadingAction(NoteriIcons.Grid4, stringResource(R.string.all_folders)) { actions.onOpenFolder(null) }
            } }
            if (look.open(LibrarySection.FOLDERS)) full(SHELF_KEY) {
                LazyRow(Modifier.bleed(Space.screen), horizontalArrangement = Arrangement.spacedBy(Space.gridH),
                    contentPadding = PaddingValues(horizontal = Space.screen), state = shelf) {
                    items(shownPockets, key = { FOLDER_KEY + it.folder.id }) { f ->
                        FolderCell(f, { actions.onOpenFolder(f.folder.id) },
                            Modifier.draggedCell(drag, slots, FOLDER_KEY + f.folder.id, onShelf = true).then(if (drag.dragFolder == f.folder.id) Modifier else Modifier.animateItem())
                                .width(Sizes.folderPocketWidth).dropTarget(drag, f.folder.id).folderMenuAction(f, actions))
                    }
                }
            }
        }
        if (showRecent && filter == DocFilter.ALL && reopen.size >= 2) {
            full("reopen-heading") { FoldHeading(stringResource(R.string.lib_reopen), look.open(LibrarySection.REOPEN), { look.onFold(LibrarySection.REOPEN) }) }
            if (look.open(LibrarySection.REOPEN)) full("reopen") { ReopenRow(reopen, actions.onOpenDoc, Modifier.bleed(Space.screen)) }
        }
        if (data.docs.isNotEmpty()) {
            full("recent-heading") { FoldHeading(stringResource(R.string.lib_notes), look.open(LibrarySection.NOTES), { look.onFold(LibrarySection.NOTES) }) {
                HeadingAction(if (look.list) NoteriIcons.Grid4 else NoteriIcons.List, stringResource(if (look.list) R.string.view_grid else R.string.view_list)) { look.onList(!look.list) }
            } }
            // Filters earn their row only when there is something to tell apart.
            if (look.open(LibrarySection.NOTES) && mixed) full("chips") { FilterChips(chips, filter, onFilter, Modifier.bleed(Space.screen), field = deskField()) }
        }
        if (data.loaded && data.docs.isEmpty() && pockets.isEmpty()) {
            full("empty") {
                Text(stringResource(R.string.library_empty), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.l))
            }
        }
        if (look.open(LibrarySection.NOTES)) docItems(shown, actions, drag, slots, look.list)
    }
}

internal fun LazyStaggeredGridScope.full(key: String, content: @Composable () -> Unit) =
    item(key = key, contentType = key, span = StaggeredGridItemSpan.FullLine) { content() }

internal fun LazyStaggeredGridScope.docItems(docs: List<Doc>, actions: LibraryActions, drag: DragState? = null, slots: Slots? = null, list: Boolean = false) {
    if (list) {
        items(docs, key = { it.id }, contentType = { "row" }, span = { StaggeredGridItemSpan.FullLine }) { d ->
            val mod = if (drag != null && slots != null) Modifier.draggedCell(drag, slots, d.id).then(if (drag.dragId == d.id) Modifier else Modifier.animateItem()) else Modifier
            DocRow(d, onOpen = { actions.onOpenDoc(d.id) }, onMore = { actions.onMenu(Target.OfDoc(d)) }, modifier = mod)
        }
        return
    }
    items(docs, key = { it.id }, contentType = { "doc" }) { d ->
        val mod = if (drag != null && slots != null) Modifier.draggedCell(drag, slots, d.id).then(if (drag.dragId == d.id) Modifier else Modifier.animateItem()) else Modifier
        DocCell(
            d, onOpen = { actions.onOpenDoc(d.id) }, onMore = { actions.onMenu(Target.OfDoc(d)) }, modifier = mod,
            onLongPress = if (drag == null) ({ actions.onMenu(Target.OfDoc(d)) }) else null,
        )
    }
}

/** The grid owns the long-press of a pocket; this keeps its menu reachable for TalkBack. */
internal fun Modifier.folderMenuAction(f: FolderUi, actions: LibraryActions): Modifier =
    semantics { onLongClick { actions.onMenu(Target.OfFolder(f.folder)); true } }

/** 21sp bold heading; with [onClick] it gets a chevron ("Thư mục ›"). */
@Composable
internal fun SectionHeading(text: String, onClick: (() -> Unit)?) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(top = Space.s).heightIn(min = Sizes.touchMin)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = NoteriTheme.type.title, color = c.ink)
        if (onClick != null) Icon(NoteriIcons.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = Space.xs).size(Sizes.iconSmall))
    }
}
