package vn.noteri.feature.library

import vn.noteri.core.model.Folder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.R
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.AddButton
import vn.noteri.nav.home.HomeScreen

/** Library tab inside Home: wires [LibraryViewModel] to the stateless screen, the "+" create sheet and overlays. */
@Composable
fun LibraryHome(
    vm: LibraryViewModel,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onOpenDoc: (String) -> Unit,
    onOpenFolder: (String?) -> Unit,
) {
    val data by vm.data.collectAsState()
    val filter by vm.filter.collectAsState()
    val columns by vm.columns.collectAsState()
    val sort by vm.sort.collectAsState()
    val settings = (androidx.compose.ui.platform.LocalContext.current.applicationContext as vn.noteri.App).container.settings
    val showRecent by remember { settings.flow.map { it.showRecent } }.collectAsState(settings.last?.showRecent ?: false)
    val folded by vm.folded.collectAsState()
    val list by vm.list.collectAsState()
    val look = remember(folded, list, vm) { LibraryLook(folded, list, vm::toggleFold, vm::setList) }
    val overlays = remember { OverlayState() }
    val pending = (androidx.compose.ui.platform.LocalContext.current.applicationContext as vn.noteri.App).container.pendingAction
    val action by pending.collectAsState()
    androidx.compose.runtime.LaunchedEffect(action) {
        if (action == "record") { pending.value = null; overlays.open(Overlay.Record()) }
    }
    // Callbacks read the newest data through a state, so a changed doc recomposes its own cell and not every cell.
    val latest = rememberUpdatedState(data)
    val open = remember(overlays, onOpenDoc) { openDocIn(overlays, { latest.value }, onOpenDoc) }
    val actions = remember(open, onOpenFolder, vm) { LibraryActions(open, onOpenFolder, { overlays.open(Overlay.Menu(it)) }, vm::reorder, vm::moveDoc, onReorderFolders = vm::reorderFolders, onMoveFolder = vm::moveFolder) }
    val recent = remember(data, filter, sort) { vm.recent(data, filter, sort) }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            onSettings = onSettings, onSearch = onSearch, onAdd = { overlays.open(Overlay.Create) },
            library = {
                LibraryScreen(
                    data, recent, filter, columns, vm::setFilter, { vm.setColumns(it) }, onSettings, onSearch, actions,
                    bottomPadding = Sizes.tabBarHeight + Space.xxxl + nav, showRecent = showRecent, look = look,
                )
            },
        )
        LibraryOverlays(overlays, vm, data, parentId = null, onOpen = open,
            snackPadding = PaddingValues(bottom = Sizes.tabBarHeight + Space.xxl + nav, start = Space.screen, end = Space.screen))
    }
}

/** A folder (or the all-folders list when [folderId] is null) with its own floating "+" that creates inside it. */
@Composable
fun FolderHost(
    vm: LibraryViewModel,
    folderId: String?,
    onBack: () -> Unit,
    onOpenDoc: (String) -> Unit,
    onOpenFolder: (String?) -> Unit,
) {
    val data by vm.data.collectAsState()
    val columns by vm.columns.collectAsState()
    val sort by vm.sort.collectAsState()
    val overlays = remember { OverlayState() }
    // Callbacks read the newest data through a state, so a changed doc recomposes its own cell and not every cell.
    val latest = rememberUpdatedState(data)
    val open = remember(overlays, onOpenDoc) { openDocIn(overlays, { latest.value }, onOpenDoc) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val said = remember<(Folder?) -> Unit>(ctx, overlays) { { p ->
        overlays.message = if (p == null) ctx.getString(R.string.moved_root) else ctx.getString(R.string.moved_out, p.name)
    } }
    val moveUp = remember<(String) -> Unit>(vm, said) { { id -> latest.value.docs.firstOrNull { it.id == id }?.let { vm.moveUp(it, said) } } }
    val folderUp = remember<(String) -> Unit>(vm, said) { { id -> latest.value.folder(id)?.let { vm.moveUp(it, said) } } }
    val actions = remember(open, onOpenFolder, vm) { LibraryActions(open, onOpenFolder, { overlays.open(Overlay.Menu(it)) }, vm::reorder, vm::moveDoc, moveUp, vm::reorderFolders, vm::moveFolder, folderUp) }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) {
        FolderScreen(folderId, data, sort, columns, { vm.setColumns(it) }, onBack, actions, bottomPadding = Sizes.addButton + Space.xxxl + nav, list = vm.list.collectAsState().value)
        AddButton({ overlays.open(Overlay.Create) }, Modifier.align(Alignment.BottomEnd).padding(end = Space.screen, bottom = nav + Sizes.tabBarGap))
        LibraryOverlays(overlays, vm, data, parentId = folderId, onOpen = open,
            snackPadding = PaddingValues(bottom = Sizes.addButton + Space.xxl + nav, start = Space.screen, end = Space.screen))
    }
}

@Composable
fun SearchHost(vm: LibraryViewModel, onBack: () -> Unit, onOpenDoc: (String) -> Unit, onOpenFolder: (String?) -> Unit, onOpenPage: (String, Int) -> Unit = { id, _ -> onOpenDoc(id) }) {
    val data by vm.data.collectAsState()
    val columns by vm.columns.collectAsState()
    val overlays = remember { OverlayState() }
    // Callbacks read the newest data through a state, so a changed doc recomposes its own cell and not every cell.
    val latest = rememberUpdatedState(data)
    val open = remember(overlays, onOpenDoc) { openDocIn(overlays, { latest.value }, onOpenDoc) }
    val actions = remember(open, onOpenFolder, vm) { LibraryActions(open, onOpenFolder, { overlays.open(Overlay.Menu(it)) }, vm::reorder, vm::moveDoc, onReorderFolders = vm::reorderFolders, onMoveFolder = vm::moveFolder) }
    val container = (androidx.compose.ui.platform.LocalContext.current.applicationContext as vn.noteri.App).container
    val prefs by container.settings.flow.collectAsState(vn.noteri.feature.settings.AppPrefs())
    var consent by remember { androidx.compose.runtime.mutableStateOf(false) }
    val hw = remember(prefs.recognize, onOpenPage) {
        HandwritingSearch(prefs.recognize == 1, prefs.recognize == 0, container.recognition::search, { consent = true }, onOpenPage, container.texts::search)
    }
    SearchScreen(data, columns, onBack, actions, hw)
    if (consent) vn.noteri.feature.recognize.RecognizeConsentSheet(onAgree = { consent = false; container.recognition.enable() }, onLater = { consent = false })
    LibraryOverlays(overlays, vm, data, parentId = null, onOpen = open, snackPadding = PaddingValues(bottom = Space.xxl))
}
