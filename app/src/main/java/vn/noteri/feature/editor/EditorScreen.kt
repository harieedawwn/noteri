package vn.noteri.feature.editor

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.editor.canvas.InkSurfaceView
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.SurfaceConfig
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.editor.ui.BrushSheet
import vn.noteri.feature.editor.ui.EditorMenu
import vn.noteri.feature.editor.ui.EditorTopBar
import vn.noteri.feature.editor.ui.PageStrip
import vn.noteri.feature.editor.ui.ToolDock
import vn.noteri.feature.library.docBounds

/** Route entry: owns the ViewModel, saves on pause. */
@Composable
fun EditorHost(docId: String, page: Int, onBack: () -> Unit, onCalibrate: () -> Unit) {
    val container = (LocalContext.current.applicationContext as App).container
    val vm: EditorViewModel = viewModel(key = "editor-$docId", factory = EditorViewModel.factory(container, docId, page))
    val ui by vm.ui.collectAsState()
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.save(thumbnail = true) }
    EditorContent(
        ui = ui, document = vm.document, callbacks = vm, docId = docId, backdrop = vm.backdrop,
        onBack = { vm.save(thumbnail = true); onBack() },
        onTool = vm::selectTool, onBrush = vm::setBrush, onAddPage = vm::addPage, onDeletePage = vm::deletePage,
        onGoTo = vm::goTo, onCalibrate = onCalibrate,
        onFinger = { scope.launch { container.inkPrefs.setDrawWithFinger(it) } },
        onPalm = { scope.launch { container.inkPrefs.setPalmRejection(it) } },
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
    backdrop: vn.noteri.feature.pdf.PdfBackdrop? = null,
) {
    val c = NoteriTheme.colors
    val ctx = LocalContext.current
    val debug = remember { ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
    var sheet by remember { mutableStateOf(Sheet.NONE) }
    var dockEdge by remember { mutableIntStateOf(0) }
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= TABLET_DP
    val tool = ui.tool
    val brush = ui.brushFor(tool)
    val config = SurfaceConfig(
        kind = tool.kind, ink = tool.ink ?: vn.noteri.core.model.InkTool.PEN, argb = brush.argb, size = brush.size,
        eraserRadius = if (tool.kind == ToolKind.ERASER) ui.ink.eraserSize.takeIf { it > 0f } ?: brush.size else brush.size,
        stylusOffset = ui.ink.stylusOffset, fingerOffset = ui.ink.fingerOffset,
        drawWithFinger = ui.ink.drawWithFinger, palmRejection = ui.ink.palmRejection, smoothing = ui.ink.smoothing,
        reducedMotion = NoteriTheme.reducedMotion, deskArgb = c.bg.toArgb(), lineArgb = c.line.toArgb(),
        accentArgb = c.accent.toArgb(), debugOverlay = debug,
    )
    Column(Modifier.fillMaxSize().background(c.bg)) {
        EditorTopBar(ui.title, ui.page, ui.pageCount, ui.canUndo, ui.canRedo, onBack,
            callbacks::undo, callbacks::redo, { sheet = Sheet.PAGES }, { sheet = Sheet.MENU })
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds().docBounds(docId)) {
            if (document != null) {
                var bound by remember { mutableStateOf<InkDocument?>(null) }
                var view by remember { mutableStateOf<InkSurfaceView?>(null) }
                AndroidView(
                    factory = { InkSurfaceView(it).also { v -> v.callbacks = callbacks; view = v } },
                    modifier = Modifier.fillMaxSize(),
                    update = { v ->
                        v.config = config
                        if (bound !== document) { v.bind(document, ui.paper, ui.page, backdrop); bound = document }
                    },
                )
                LaunchedEffect(ui.tick) { view?.refresh() }
                LaunchedEffect(ui.scrollTo.first) { if (ui.scrollTo.second >= 0) view?.scrollToPage(ui.scrollTo.second, animate = true) }
            }
            val align = when (if (tablet) dockEdge else 0) { -1 -> Alignment.BottomStart; 1 -> Alignment.BottomEnd; else -> Alignment.BottomCenter }
            ToolDock(
                tools = ToolRegistry.all, selected = tool, color = if (tool.colors.isEmpty()) null else Color(brush.argb),
                collapsed = ui.drawing, onSelect = { onTool(it.id) }, onOptions = { sheet = Sheet.BRUSH },
                onDragEdge = if (tablet) { e -> dockEdge = e } else null,
                modifier = Modifier.align(align).navigationBarsPadding()
                    .padding(bottom = EditorTokens.dockBottom, start = EditorTokens.pageMargin, end = EditorTokens.pageMargin),
            )
        }
    }
    when (sheet) {
        Sheet.BRUSH -> BrushSheet(tool, brush, ui.ink.recentColors, { onBrush(tool, it) }) { sheet = Sheet.NONE }
        Sheet.PAGES -> if (document != null) PageStrip(document, ui.paper, ui.page,
            onPick = { onGoTo(it); sheet = Sheet.NONE }, onNewPage = { onAddPage(); sheet = Sheet.NONE }) { sheet = Sheet.NONE }
        Sheet.MENU -> EditorMenu(
            ui.ink.drawWithFinger, ui.ink.palmRejection, single = ui.pageCount <= 1, pdf = ui.pdf,
            onNewPage = { onAddPage(); sheet = Sheet.NONE }, onDeletePage = { onDeletePage(ui.page); sheet = Sheet.NONE },
            onCalibrate = { sheet = Sheet.NONE; onCalibrate() }, onFinger = onFinger, onPalm = onPalm,
        ) { sheet = Sheet.NONE }
        Sheet.NONE -> Unit
    }
}

private enum class Sheet { NONE, BRUSH, PAGES, MENU }
private const val TABLET_DP = 600
