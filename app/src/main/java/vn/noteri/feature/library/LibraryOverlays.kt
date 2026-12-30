package vn.noteri.feature.library

import androidx.compose.runtime.LaunchedEffect
import vn.noteri.core.sound.UiSound
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.design.components.UndoSnack
import vn.noteri.core.data.library.descendantIds
import vn.noteri.core.model.Doc
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper

/** What a ⋯ menu or long-press is about. */
sealed interface Target {
    data class OfDoc(val doc: Doc) : Target
    data class OfFolder(val folder: Folder) : Target
}

/** The single overlay that is open at a time (sheet or dialog). */
sealed interface Overlay {
    data object Create : Overlay
    data object NewPage : Overlay
    data object NewText : Overlay
    data object NewFolder : Overlay
    data class Menu(val target: Target) : Overlay
    data class Rename(val target: Target) : Overlay
    data class PaperOf(val doc: Doc) : Overlay
    data class ColorOf(val folder: Folder) : Overlay
    data class IconOf(val folder: Folder) : Overlay
    data class MoveOf(val target: Target) : Overlay
    data class Record(val next: vn.noteri.feature.audio.RecordNext? = null) : Overlay
    data object ImageSource : Overlay
    data class Player(val doc: Doc) : Overlay
}

/** Docs of kind AUDIO open in the player sheet; everything else goes to [onOpenDoc] (the editor). */
fun openDocIn(state: OverlayState, data: () -> LibraryData, onOpenDoc: (String) -> Unit): (String) -> Unit = { id ->
    val d = data().docs.firstOrNull { it.id == id }
    if (d != null && d.kind == vn.noteri.core.model.DocKind.AUDIO) state.open(Overlay.Player(d)) else onOpenDoc(id)
}

@Stable
class OverlayState {
    var current by mutableStateOf<Overlay?>(null)
    var message by mutableStateOf<String?>(null)
    fun open(o: Overlay) { current = o }
    fun close() { current = null }
}

/**
 * All library sheets, dialogs and the undo snackbar. [parentId] is where new items land (null = library root).
 * [onOpen] opens a doc in the editor.
 */
@Composable
fun LibraryOverlays(
    state: OverlayState,
    vm: LibraryViewModel,
    data: LibraryData,
    parentId: String?,
    onOpen: (String) -> Unit,
    snackPadding: PaddingValues,
) {
    val soon = stringResource(R.string.soon)
    val pdfImport = vn.noteri.feature.pdf.LocalPdfImport.current
    val ov = state.current
    val imageFailed = stringResource(R.string.image_failed)
    val imageImport = rememberImageDocImport(parentId, { state.close(); onOpen(it) }, { state.close(); state.message = imageFailed })
    val noteCtx = androidx.compose.ui.platform.LocalContext.current
    val openText = vn.noteri.feature.text.rememberTextOpen(parentId, onOpen) { state.message = it }
    val backupAppCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val backup = remember { (backupAppCtx as vn.noteri.App).container.backup }
    vn.noteri.feature.backup.BackupDialogs(backup, backup.ui.collectAsState().value)
    // The picker lives here, not in the menu: closing the menu unmounts its rows and would drop the result.
    var exportFolderId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val exportPick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri -> val id = exportFolderId; exportFolderId = null; if (uri != null && id != null) backup.exportFolder(uri, id) }
    when (ov) {
        null -> Unit
        Overlay.Create -> NoteriSheet(state::close, stringResource(R.string.add_new)) {
            val appCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
            val container = remember { (appCtx as vn.noteri.App).container }
            val recState = container.recorder.state.collectAsState().value
            val hold = vn.noteri.feature.audio.rememberHoldRecord({ state.open(Overlay.Record(it)) }, { state.close() })
            if (recState != vn.noteri.feature.audio.AudioRecorder.State.Idle) {
                vn.noteri.feature.audio.HoldBar(hold.zone.value, Modifier.padding(bottom = Space.m))
            }
            CreateTiles(
                audioPress = hold.modifier, audioRecording = recState != vn.noteri.feature.audio.AudioRecorder.State.Idle,
                onPage = { state.open(Overlay.NewPage) },
                onNote = { state.close(); vn.noteri.feature.capture.QuickCapture.openFromApp(noteCtx, folderId = parentId) },
                onPdf = { state.close(); if (pdfImport != null) pdfImport.pick(parentId) else state.message = soon },
                onImage = { state.open(Overlay.ImageSource) },
                onAudio = { state.open(Overlay.Record()) },
                onFolder = { state.open(Overlay.NewFolder) },
                onText = { state.open(Overlay.NewText) },
            )
        }
        Overlay.NewText -> NoteriSheet(state::close, stringResource(R.string.create_text)) {
            ActionRow(NoteriIcons.Plus, stringResource(R.string.text_new_blank), { state.close(); vm.createText(parentId, onOpen) })
            ActionRow(NoteriIcons.File, stringResource(R.string.text_open_file), { state.close(); openText() })
        }
        Overlay.ImageSource -> vn.noteri.feature.editor.tools.ImageSourceSheet(
            { state.close(); imageImport.pickGallery() }, { state.close(); imageImport.takePhoto() }, state::close,
        )
        is Overlay.Record -> {
            val saved = stringResource(R.string.audio_saved)
            vn.noteri.feature.audio.RecorderSheet(parentId, ov.next, { state.close(); state.message = saved }, state::close)
        }
        is Overlay.Player -> vn.noteri.feature.audio.PlayerSheet(ov.doc.id, ov.doc.title.ifBlank { stringResource(R.string.audio_record_title) }, state::close)
        Overlay.NewPage -> {
            val remembered = vm.paperDefault.collectAsState().value
            var paper by remember(remembered) { mutableStateOf(remembered) }
            NoteriSheet(state::close, stringResource(R.string.create_page)) {
                PaperPicker(paper, { paper = it }, showSize = true)
                androidx.compose.material3.Button(
                    onClick = { state.close(); vm.createPage(paper, parentId, onOpen) },
                    shape = Shapes.button, modifier = Modifier.fillMaxWidth().padding(top = Space.xl),
                ) { Text(stringResource(R.string.create_confirm), style = NoteriTheme.type.headline) }
            }
        }
        Overlay.NewFolder -> NewFolderSheet(
            remember { vm.nextFolderColor() }, { name, color, icon -> vm.createFolder(name, parentId, color, icon); state.close() }, state::close,
        )
        is Overlay.Menu -> NoteriSheet(state::close, targetName(ov.target)) { MenuRows(ov.target, targetName(ov.target), state, vm, onOpen, soon) { f ->
                exportFolderId = f.id; exportPick.launch("${f.name.ifBlank { "Noteri" }}.noteri")
            } }
        is Overlay.Rename -> {
            val t = ov.target
            NameDialog(stringResource(R.string.action_rename), targetName(t), stringResource(R.string.save), { name ->
                when (t) { is Target.OfDoc -> vm.rename(t.doc, name); is Target.OfFolder -> vm.rename(t.folder, name) }
                state.close()
            }, state::close)
        }
        is Overlay.PaperOf -> {
            var paper by remember(ov.doc.id) { mutableStateOf(ov.doc.paper) }
            NoteriSheet(state::close, stringResource(R.string.action_paper)) {
                PaperPicker(paper, { paper = it }, showSize = false)
                androidx.compose.material3.Button(
                    onClick = { vm.setPaper(ov.doc, paper); state.close() },
                    shape = Shapes.button, modifier = Modifier.fillMaxWidth().padding(top = Space.xl),
                ) { Text(stringResource(R.string.save), style = NoteriTheme.type.headline) }
            }
        }
        is Overlay.ColorOf -> NoteriSheet(state::close, stringResource(R.string.action_folder_color)) {
            FolderColorPicker(ov.folder.colorIndex, { vm.recolor(ov.folder, it); state.close() })
        }
        is Overlay.IconOf -> NoteriSheet(state::close, stringResource(R.string.action_folder_icon)) {
            FolderIconPicker(ov.folder.icon, ov.folder.colorIndex, { vm.setIcon(ov.folder, it); state.close() }, name = ov.folder.name)
        }
        is Overlay.MoveOf -> {
            val t = ov.target
            val exclude = if (t is Target.OfFolder) descendantIds(data.folders, t.folder.id).toSet() else emptySet()
            NoteriSheet(state::close, stringResource(R.string.action_move)) {
                MoveList(data, exclude) { dest ->
                    when (t) { is Target.OfDoc -> vm.move(t.doc, dest); is Target.OfFolder -> vm.move(t.folder, dest) }
                    state.close()
                }
            }
        }
    }
    SnackLayer(state, vm, snackPadding)
}

@Composable
private fun MenuRows(t: Target, name: String, state: OverlayState, vm: LibraryViewModel, onOpen: (String) -> Unit, soon: String, onExportFolder: (Folder) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val unsupported = stringResource(R.string.widget_pin_unsupported)
    val movedOut = stringResource(R.string.moved_out)
    val movedRoot = stringResource(R.string.moved_root)
    fun movedMsg(p: Folder?) = if (p == null) movedRoot else String.format(movedOut, p.name)
    when (t) {
        is Target.OfDoc -> Column {
            ActionRow(NoteriIcons.Pen, stringResource(R.string.action_rename), { state.open(Overlay.Rename(t)) })
            val typed = t.doc.kind == vn.noteri.core.model.DocKind.TEXT
            if (!typed) ActionRow(NoteriIcons.Palette, stringResource(R.string.action_paper), { state.open(Overlay.PaperOf(t.doc)) })
            ActionRow(NoteriIcons.Copy, stringResource(R.string.action_duplicate), { state.close(); vm.duplicate(t.doc) })
            ActionRow(NoteriIcons.Move, stringResource(R.string.action_move), { state.open(Overlay.MoveOf(t)) })
            if (t.doc.folderId != null) ActionRow(NoteriIcons.ArrowUp, stringResource(R.string.action_move_up), { state.close(); vm.moveUp(t.doc) { p -> state.message = movedMsg(p) } })
            // Widgets draw pages; a text document has none.
            if (!typed) ActionRow(NoteriIcons.Pin, stringResource(R.string.action_pin), {
                state.close()
                scope.launch { if (!vn.noteri.widget.WidgetPinner.pin(context, t.doc)) state.message = unsupported }
            })
            ActionRow(NoteriIcons.Trash, stringResource(R.string.action_delete), { state.close(); vm.delete(t.doc, name) }, danger = true)
        }
        is Target.OfFolder -> Column {
            ActionRow(NoteriIcons.Archive, stringResource(R.string.backup_folder), { state.close(); onExportFolder(t.folder) })
            ActionRow(NoteriIcons.Pen, stringResource(R.string.action_rename), { state.open(Overlay.Rename(t)) })
            ActionRow(NoteriIcons.Palette, stringResource(R.string.action_folder_color), { state.open(Overlay.ColorOf(t.folder)) })
            ActionRow(NoteriIcons.Star, stringResource(R.string.action_folder_icon), { state.open(Overlay.IconOf(t.folder)) })
            if (t.folder.parentId != null) ActionRow(NoteriIcons.ArrowUp, stringResource(R.string.action_move_up), { state.close(); vm.moveUp(t.folder) { p -> state.message = movedMsg(p) } })
            ActionRow(NoteriIcons.Move, stringResource(R.string.action_move), { state.open(Overlay.MoveOf(t)) })
            ActionRow(NoteriIcons.Trash, stringResource(R.string.action_delete), { state.close(); vm.delete(t.folder) }, danger = true)
        }
    }
}

@Composable
private fun targetName(t: Target): String = when (t) {
    is Target.OfDoc -> displayTitle(t.doc)
    is Target.OfFolder -> t.folder.name
}

/** Undo snackbar (delete) or a plain message ("Sắp có"), floating above the tab bar. */
@Composable
private fun SnackLayer(state: OverlayState, vm: LibraryViewModel, pad: PaddingValues) {
    val undo = vm.undo.collectAsState().value
    val msg = state.message
    LaunchedEffect(undo) { if (undo != null) UiSound.Delete.play() }
    Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.BottomCenter) {
        when {
            undo != null -> UndoSnack(
                stringResource(if (undo.isFolder) R.string.deleted_folder else R.string.deleted_doc, undo.name),
                stringResource(R.string.undo), vm::undoDelete, vm::dismissUndo, Modifier.widthIn(max = Sizes.sheetMaxWidth),
            )
            msg != null -> UndoSnack(msg, null, {}, { state.message = null }, Modifier.widthIn(max = Sizes.sheetMaxWidth))
        }
    }
}
