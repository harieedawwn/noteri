package vn.noteri.feature.editor

import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.design.horizontalSafeArea
import vn.noteri.core.model.PenGrips
import vn.noteri.core.sound.UiSound
import android.content.pm.ApplicationInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import vn.noteri.core.design.components.UndoSnack
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import vn.noteri.core.design.Space
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.editor.canvas.InkSurfaceView
import vn.noteri.feature.editor.input.GestureMap
import vn.noteri.feature.editor.ui.EditorDock
import vn.noteri.core.data.settings.DockPos
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.SurfaceConfig
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ImageStore
import vn.noteri.feature.editor.objects.TapeObj
import vn.noteri.feature.editor.objects.TapeState
import vn.noteri.feature.editor.select.ColorSheet
import vn.noteri.feature.editor.select.CropSheet
import vn.noteri.feature.editor.select.ObjectActions
import vn.noteri.feature.editor.select.SelAction
import vn.noteri.feature.editor.select.SelectionBar
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.select.SnapLevel
import vn.noteri.feature.editor.select.Typing
import vn.noteri.feature.editor.select.TypingBar
import vn.noteri.feature.editor.tools.ImageSourceSheet
import vn.noteri.feature.editor.tools.ShapeMode
import vn.noteri.feature.editor.tools.ShapeSheet
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.editor.ui.DockPanel
import vn.noteri.feature.editor.ui.EditorMenu
import vn.noteri.feature.editor.ui.EditorTopBar
import vn.noteri.feature.editor.ui.PageStrip
import vn.noteri.feature.editor.ui.QuickAim
import vn.noteri.feature.editor.ui.ToolPanel
import vn.noteri.feature.library.docBounds
import vn.noteri.feature.library.isMoving
import vn.noteri.feature.editor.canvas.SnapshotImage
import vn.noteri.feature.editor.canvas.rememberSurfaceSnapshot
import androidx.compose.ui.graphics.graphicsLayer

/** Route entry: owns the ViewModel, saves on pause. */
@Composable
fun EditorHost(docId: String, page: Int, onBack: () -> Unit, onCalibrate: () -> Unit, onOpenDoc: (String) -> Unit = {}) {
    val container = (LocalContext.current.applicationContext as App).container
    val vm: EditorViewModel = viewModel(key = "editor-$docId", factory = EditorViewModel.factory(container, docId, page))
    val ui by vm.ui.collectAsState()
    val scope = rememberCoroutineScope()
    // Pause (also the start of a swipe home / to recents) only writes ink; the thumbnail is drawn at stop, after the
    // system animation, so its CPU work does not compete with that animation's frames.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.text.end(); vm.save() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.save(thumbnail = true) }
    // Back (arrow or gesture, same path) starts the exit transition: save the ink now, but quietly; the library row
    // and thumbnail update in onCleared, after the transition, so the grid does not re-sort under the moving page.
    val anim = vn.noteri.feature.library.LocalAnimatedScope.current
    if (anim != null) LaunchedEffect(anim) {
        androidx.compose.runtime.snapshotFlow { anim.transition.targetState }
            .collect { if (it == androidx.compose.animation.EnterExitState.PostExit) { vm.text.end(); vm.save(quiet = true) } }
    }
    val keepOn by remember { container.settings.flow.map { it.keepScreenOn } }.collectAsState(false)
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(keepOn) { view.keepScreenOn = keepOn; onDispose { view.keepScreenOn = false } }
    val context = LocalContext.current
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importImage(context.contentResolver, uri) else vm.dismissImage()
    }
    // Saveable: the camera app can get this Activity recreated while it is in front.
    var cameraTarget by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraTarget
        if (ok && uri != null) vm.importImage(context.contentResolver, uri) else vm.dismissImage()
    }
    val openLinked by androidx.compose.runtime.rememberUpdatedState(onOpenDoc)
    val linkGone = stringResource(R.string.link_gone)
    LaunchedEffect(vm) { vm.openDoc.collect { id -> if (id != null) openLinked(id) else android.widget.Toast.makeText(context, linkGone, android.widget.Toast.LENGTH_SHORT).show() } }
    val saveFailedMsg = stringResource(R.string.save_failed)
    // With the top bar hidden (4-finger tap) system back shows it again before it leaves the page.
    androidx.activity.compose.BackHandler(enabled = ui.chromeHidden) { vm.showChrome() }
    LaunchedEffect(ui.saveError) { if (ui.saveError > 0) android.widget.Toast.makeText(context, saveFailedMsg, android.widget.Toast.LENGTH_LONG).show() }
    val actions = remember(vm) {
        ObjectActions(
            onSelection = { a ->
                when (a) {
                    SelAction.DELETE -> vm.selectionDelete()
                    SelAction.DUPLICATE -> vm.selectionDuplicate()
                    SelAction.LOCK -> vm.selectionLock()
                    SelAction.FLIP -> vm.selectionFlip()
                    SelAction.CROP -> vm.openCrop(true)
                    SelAction.EDIT_TEXT -> vm.selectionEditText()
                    SelAction.TIDY -> vm.selectionAutoLayout()
                    SelAction.STRAIGHTEN -> vm.selectionTidyInk(true)
                    SelAction.NEATEN -> vm.selectionTidyInk(false)
                    SelAction.COLOR, SelAction.MORE -> Unit
                }
            },
            onRecolor = vm::selectionRecolor, onTextStyle = vm.text::style, onTextEnd = vm.text::end, onShapeMode = vm::setShape, onSnap = vm::setSnap,
            onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onCamera = { val u = vm.cameraUri(); cameraTarget = u; camera.launch(u) },
            onImageDismiss = vm::dismissImage,
            cropStart = { (vm.selectionSingle() as? vn.noteri.feature.editor.objects.ImageObj)?.crop ?: vn.noteri.feature.editor.objects.Crop() },
            onCrop = vm::selectionCrop, onCropClose = { vm.openCrop(false) },
            onLockCenter = vm::setLockCenter, onFit = vm::fitPage, onRename = vm::rename, onToggleSaved = vm::toggleSavedColor, onEraserWhole = vm::setEraserWhole,
            onDockPos = vm::setDockPos, dock = vm.dock.ops, onMindEdge = vm::setMindEdge, onAddPaper = vm::addPaperPage,
            contents = vn.noteri.feature.editor.ui.ContentsOps(vm.pageMarks::toggle, vm.pageMarks::rename),
            links = vn.noteri.feature.links.LinkOps(vm::linkable, vm::backlinks, vm::openLink, vm::insertLink),
            options = vn.noteri.feature.editor.select.ObjectOptionOps(
                onAlpha = vm::selectionAlpha, onOrder = vm::selectionOrder, onTextStep = vm::selectionTextStep,
                onGroup = vm::selectionGroup, onUngroup = vm::selectionUngroup, onGroupStyle = vm::selectionGroupStyle,
                onLine = vm::selectionLine,
            ),
        )
    }
    EditorContent(
        ui = ui, document = vm.document, callbacks = vm, docId = docId, backdrop = vm.backdrop, selection = vm.selection, images = vm.images, actions = actions,
        onBack = onBack,
        onTool = vm::selectTool, onBrush = vm::setBrush, onAddPage = vm::addPage, onDeletePage = vm::deletePage,
        onGoTo = vm::goTo, onCalibrate = onCalibrate,
        onFinger = { scope.launch { container.inkPrefs.setDrawWithFinger(it) } },
        onPalm = { scope.launch { container.inkPrefs.setPalmRejection(it) } },
        onDismissNote = vm::clearHistoryNote, onShowChrome = { vm.showChrome() },
        exportSource = vm::exportSource,
        tapes = vm.tapes, typing = vm.text.typing, resume = vm.resumeView, thumbBackground = vm::stripBackground,
        // Read the page at call time from the view model: the effect that calls this outlives the composition it started in.
        onSaveView = { s -> container.viewMemory.put(docId, s); val page = vm.ui.value.page; container.appScope.launch { container.library.markOpened(docId, page) } },
    )
}

/** Stateless editor UI (screenshot tests render it with a fake document). */
@Composable
fun EditorContent(
    ui: EditorUi,
    document: InkDocument?,
    callbacks: SurfaceCallbacks,
    docId: String,
    onBack: () -> Unit,
    onTool: (String) -> Unit,
    onBrush: (ToolSpec, BrushPref) -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: (Int) -> Unit,
    onGoTo: (Int) -> Unit,
    onCalibrate: () -> Unit,
    onFinger: (Boolean) -> Unit,
    onPalm: (Boolean) -> Unit,
    backdrop: vn.noteri.feature.pdf.Backdrop? = null,
    selection: SelectionModel = remember { SelectionModel() },
    images: ImageStore? = null,
    actions: ObjectActions = ObjectActions.None,
    onDismissNote: () -> Unit = {},
    onShowChrome: () -> Unit = {},
    exportSource: () -> vn.noteri.feature.export.ExportSource? = { null },
    resume: vn.noteri.feature.editor.canvas.ViewState? = null,
    onSaveView: (vn.noteri.feature.editor.canvas.ViewState) -> Unit = {},
    thumbBackground: (suspend (page: Int, widthPx: Int) -> android.graphics.Bitmap?)? = null,
    tapes: TapeState = remember { TapeState() },
    typing: Typing = remember { Typing() },
) {
    val c = NoteriTheme.colors
    val ctx = LocalContext.current
    val debug = remember { ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
    var sheet by remember { mutableStateOf(Sheet.NONE) }
    var view by remember { mutableStateOf<InkSurfaceView?>(null) }
    var panel by remember { mutableStateOf<DockPanel?>(null) }
    // "Canh nhanh" is waiting for its taps; afterwards what it replaced, for "Hoàn tác".
    var aiming by remember { mutableStateOf(false) }
    var aimed by remember { mutableStateOf<Pair<Boolean, PenGrips>?>(null) }
    androidx.activity.compose.BackHandler(enabled = panel != null || aiming) { panel = null; aiming = false }
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val short = isCompactHeight()
    // Phone landscape: the dock sits on the left edge until the user places it (P32, QA §I.5.1).
    val defaultSide = landscape && short && !ui.ink.dockLandscapeSet
    var dockPos by remember(landscape, defaultSide, ui.ink.dockPortrait, ui.ink.dockLandscape) {
        mutableStateOf<DockPos>(if (defaultSide) DockPos(-1, 0.5f) else if (landscape) ui.ink.dockLandscape else ui.ink.dockPortrait)
    }
    val dockFold = vn.noteri.feature.editor.ui.rememberDockFold(docId)
    val dockBottom = if (short) EditorTokens.dockBottomCompact else EditorTokens.dockBottom
    val dockTile = if (short) EditorTokens.dockTileCompact else EditorTokens.dockTile
    val snackTop = if (dockPos.edge == DockPos.TOP) dockTile + Space.xxl else EditorTokens.pageMargin
    val tool = ui.tool
    val brush = ui.brushFor(tool)
    val config = SurfaceConfig(
        kind = tool.kind, ink = tool.ink ?: vn.noteri.core.model.InkTool.PEN, argb = brush.argb, size = brush.size,
        eraserRadius = if (tool.kind == ToolKind.ERASER) ui.ink.eraserSize.takeIf { it > 0f } ?: brush.size else brush.size,
        eraserWhole = ui.ink.eraserWhole,
        stylusOffset = ui.ink.stylusOffset, fingerOffset = ui.ink.fingerOffset,
        drawWithFinger = ui.ink.drawWithFinger, palmRejection = ui.ink.palmRejection, smoothing = ui.ink.smoothing,
        reducedMotion = NoteriTheme.reducedMotion, deskArgb = c.bg.toArgb(), lineArgb = c.line.toArgb(),
        accentArgb = c.accent.toArgb(), debugOverlay = debug,
        shape = ShapeMode.of(ui.shapeIndex), snap = SnapLevel.of(ui.snap), bold = ui.bold,
        lockCenter = ui.lockCenter, magnet = ui.pdf,
        gestures = remember(ui.ink.gestureMap) { GestureMap.parse(ui.ink.gestureMap) }, textHint = stringResource(R.string.text_ghost),
        smooth = ui.ink.smooth, holdToShape = ui.ink.holdToShape,
    )
    val contents = remember(ui.tick, ui.pageCount, document) { vn.noteri.feature.editor.PageMarks({ document }, {}).contents() }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        if (!ui.chromeHidden) EditorTopBar(ui.title, ui.page, ui.pageCount, ui.canUndo, ui.canRedo, onBack,
            callbacks::undo, callbacks::redo, { sheet = Sheet.PAGES }, { sheet = Sheet.MENU }, onRename = { sheet = Sheet.RENAME },
            marked = contents.any { it.page == ui.page }, onMark = { actions.contents.onToggle(ui.page) })
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds().docBounds(docId, page = true)) {
            if (document != null) {
                var bound by remember { mutableStateOf<InkDocument?>(null) }
                // While the page opens/closes, a bitmap of the viewport stands in for the live (front-buffered) surface.
                val moving = vn.noteri.feature.library.LocalAnimatedScope.current?.isMoving() == true
                val snap = rememberSurfaceSnapshot(view, moving)
                AndroidView(
                    factory = { InkSurfaceView(it).also { v -> v.restore = resume; v.callbacks = callbacks; v.selection = selection; v.images = images; v.tapes = tapes; v.typing = typing; view = v } },
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (snap != null) 0f else 1f },
                    update = { v ->
                        v.config = config
                        v.onTouched = { if (panel != null) panel = null }
                        if (bound !== document) { v.bind(document, ui.paper, ui.page, backdrop); bound = document }
                    },
                )
                SnapshotImage(snap)
                LaunchedEffect(ui.tick) { view?.refresh() }
                // The effects below live longer than one composition: always call the newest onSaveView.
                val saveView by androidx.compose.runtime.rememberUpdatedState(onSaveView)
                LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { view?.viewState()?.let(saveView) }
                androidx.compose.runtime.DisposableEffect(view) { onDispose { view?.viewState()?.let(saveView) } }
                LaunchedEffect(ui.fitTick) { if (ui.fitTick > 0) view?.fitPage() }
                LaunchedEffect(ui.scrollTo.first) { if (ui.scrollTo.second >= 0) view?.scrollToPage(ui.scrollTo.second, animate = true) }
            }
            ui.historyNote?.let { n ->
                UndoSnack(
                    stringResource(if (n.undo) R.string.editor_undone_at else R.string.editor_redone_at, n.page + 1),
                    stringResource(R.string.editor_view), { onGoTo(n.page); onDismissNote() }, onDismissNote,
                    // The top bar already clears the status bar; only a hidden bar leaves it to us.
                    Modifier.align(Alignment.TopCenter).then(if (ui.chromeHidden) Modifier.statusBarsPadding() else Modifier)
                        .padding(top = snackTop),
                )
            }
            val info = ui.selection
            val selectable = tool.kind == ToolKind.LASSO || tool.kind == ToolKind.CURSOR || tool.kind == ToolKind.MIND || tool.kind == ToolKind.TAPE
            if (info != null && selectable && ui.textEdit == null && !ui.chromeHidden) {
                val onSel = { a: SelAction -> when (a) { SelAction.COLOR -> sheet = Sheet.COLOR; SelAction.MORE -> sheet = Sheet.OBJECT; else -> actions.onSelection(a) } }
                // Above a bottom dock; beside it (clear of its column) when the dock sits on the left or right edge.
                val side = EditorTokens.dockSideMargin + dockTile + EditorTokens.dockPad * 2 + Space.s
                val place = when (dockPos.edge) {
                    -1 -> Modifier.align(Alignment.BottomStart).padding(start = side, end = EditorTokens.pageMargin, bottom = dockBottom)
                    1 -> Modifier.align(Alignment.BottomEnd).padding(start = EditorTokens.pageMargin, end = side, bottom = dockBottom)
                    DockPos.TOP, DockPos.FLOAT -> Modifier.align(Alignment.BottomCenter).padding(start = EditorTokens.pageMargin, end = EditorTokens.pageMargin, bottom = dockBottom)
                    else -> Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = dockBottom + EditorTokens.pillHeight + dockTile, start = EditorTokens.pageMargin, end = EditorTokens.pageMargin)
                }
                SelectionBar(info, onSel, place.navigationBarsPadding().horizontalSafeArea())
            }
            if (!ui.chromeHidden) Box(Modifier.fillMaxSize().navigationBarsPadding().horizontalSafeArea()) {
                val layout = remember(ui.dockLocal, ui.ink, ui.toolBrushes) { ui.dockLayout }
                EditorDock(
                    ui, layout, dockPos, dockFold, dockBottom, actions.dock, panel, { panel = it }, { p -> dockPos = p; actions.onDockPos(landscape, p) },
                    onTool = { UiSound.Tool.play(); onTool(it.id) },
                ) { ToolPanel(ui, layout, { onBrush(tool, it) }, actions, onAim = { panel = null; aiming = true }, onClose = { panel = null }) }
                if (aiming) QuickAim(ui.ink, onCancel = { aiming = false }, onDone = { stylus, o ->
                    aiming = false; aimed = stylus to ui.ink.grips(stylus); actions.dock.onOffset(stylus, o)
                })
                aimed?.let { (stylus, before) ->
                    UndoSnack(stringResource(R.string.aim_done), stringResource(R.string.undo), { actions.dock.onGrips(stylus, before); aimed = null }, { aimed = null },
                        Modifier.align(Alignment.TopCenter).padding(top = snackTop))
                }
            }
            ui.textEdit?.let { e ->
                val under = if (dockPos.edge == 0 && !ui.chromeHidden) dockBottom + dockTile + EditorTokens.dockPad * 2 + Space.s else Space.s
                TypingOverlay(e, actions, under) { y -> view?.typingEdge = y }
            }
            if (ui.chromeHidden) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onShowChrome)
                .statusBarsPadding().height(Space.xl))
            LaunchedEffect(ui.colorsTick) {
                if (ui.colorsTick > 0) { if (tool.kind == ToolKind.SHAPE) sheet = Sheet.SHAPE else if (tool.colors.isNotEmpty()) panel = DockPanel.TOOL }
            }
        }
    }
    when (sheet) {
        Sheet.PAGES -> if (document != null) PageStrip(document, ui.paper, ui.page,
            onPick = { onGoTo(it); sheet = Sheet.NONE }, onNewPage = { onAddPage(); sheet = Sheet.NONE },
            ctx = images?.worker ?: vn.noteri.feature.editor.objects.ObjectContext.None, background = thumbBackground,
            contents = contents, ops = actions.contents) { sheet = Sheet.NONE }
        Sheet.MENU -> {
            val strips = remember(ui.tick, ui.pageCount) { document?.let { d -> (0 until d.pageCount).flatMap { p -> d.objects(p).filterIsInstance<TapeObj>().map { it.id } } }.orEmpty() }
            EditorMenu(
            ui.ink.drawWithFinger, ui.ink.palmRejection, single = ui.pageCount <= 1, pdf = ui.pdf,
            lockCenter = ui.lockCenter, onLockCenter = actions.onLockCenter, onFit = { sheet = Sheet.NONE; actions.onFit() },
            onNewPage = { onAddPage(); sheet = Sheet.NONE }, onDeletePage = { onDeletePage(ui.page); sheet = Sheet.NONE },
            onCalibrate = { sheet = Sheet.NONE; onCalibrate() }, onFinger = onFinger, onPalm = onPalm,
            onExport = { sheet = Sheet.EXPORT },
            calibrationStatus = vn.noteri.feature.calibrate.penStatusText(ui.ink.stylusOffset, ui.ink.fingerOffset),
            onCoverTapes = if (strips.isEmpty()) null else ({ tapes.coverAll(); sheet = Sheet.NONE }),
            onOpenTapes = if (strips.isEmpty()) null else ({ tapes.openAll(strips); sheet = Sheet.NONE }),
            marked = contents.any { it.page == ui.page }, onMark = { actions.contents.onToggle(ui.page); sheet = Sheet.NONE }, onLink = { sheet = Sheet.LINK }, onAddPaper = { sheet = Sheet.PAPER },
        ) { sheet = Sheet.NONE }
        }
        Sheet.PAPER -> vn.noteri.feature.editor.ui.AddPaperSheet(ui.paper, ui.page, { sheet = Sheet.NONE; actions.onAddPaper(it) }) { sheet = Sheet.NONE }
        Sheet.EXPORT -> exportSource()?.let { src ->
            vn.noteri.feature.export.ExportSheet(src, ui.page.coerceAtMost(src.pageCount - 1), ui.title, ui.pdf) { sheet = Sheet.NONE }
        } ?: run { sheet = Sheet.NONE }
        Sheet.SHAPE -> ShapeSheet(ui.shapeIndex, ui.brushFor(tool), ui.snap, actions.onShapeMode, { onBrush(tool, it) }, actions.onSnap) { sheet = Sheet.NONE }
        Sheet.COLOR -> ColorSheet(actions.onRecolor) { sheet = Sheet.NONE }
        Sheet.OBJECT -> ui.selection?.let { vn.noteri.feature.editor.select.ObjectOptionsSheet(it, actions.options) { sheet = Sheet.NONE } } ?: run { sheet = Sheet.NONE }
        Sheet.RENAME -> vn.noteri.feature.library.NameDialog(
            stringResource(R.string.action_rename), ui.title, stringResource(R.string.save),
            { actions.onRename(it); sheet = Sheet.NONE }, { sheet = Sheet.NONE },
        )
        Sheet.LINK -> vn.noteri.feature.links.LinkSheet(actions.links, onPick = { d, title ->
            sheet = Sheet.NONE
            val at = view?.viewCentre() ?: Triple(ui.page, 0f, 0f)
            actions.links.onInsert(at.first, at.second, at.third, d, title)
        }) { sheet = Sheet.NONE }
        Sheet.NONE -> Unit
    }
    LaunchedEffect(sheet) { if (sheet != Sheet.NONE) actions.onTextEnd() }
    if (ui.imagePrompt != null) ImageSourceSheet(actions.onGallery, actions.onCamera, actions.onImageDismiss)
    if (ui.cropOpen) CropSheet(actions.cropStart(), actions.onCrop, actions.onCropClose)
}

private enum class Sheet { NONE, PAGES, MENU, SHAPE, COLOR, EXPORT, OBJECT, RENAME, LINK, PAPER }

/** The typing bar on top of the keyboard, or [under] above the bottom edge without one. Closing the keyboard or going back ends typing. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.TypingOverlay(e: vn.noteri.feature.editor.select.TextEdit, actions: ObjectActions, under: androidx.compose.ui.unit.Dp, onEdge: (Float) -> Unit) {
    androidx.activity.compose.BackHandler { actions.onTextEnd() }
    val ime = WindowInsets.ime
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(e.id) {
        var shown = false
        androidx.compose.runtime.snapshotFlow { ime.getBottom(density) > 0 }.collect { up -> if (shown && !up) actions.onTextEnd(); shown = up }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onEdge(0f) } }
    TypingBar(e, actions.onTextStyle, Modifier.align(Alignment.BottomCenter).onGloballyPositioned { onEdge(it.parentLayoutCoordinates?.let { p -> p.localPositionOf(it).y } ?: 0f) }
        .windowInsetsPadding(ime.union(WindowInsets.navigationBars.add(WindowInsets(bottom = under)))).horizontalSafeArea().padding(horizontal = Space.s).padding(bottom = Space.xs))
}
