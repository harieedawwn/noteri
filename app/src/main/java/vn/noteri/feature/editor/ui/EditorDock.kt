package vn.noteri.feature.editor.ui

import vn.noteri.core.design.LocalUiPrefs
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.model.PenGrips
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.tools.CursorTool
import vn.noteri.feature.editor.tools.ToolSpec
import kotlin.math.exp

/** What the dock and its popover can ask the editor to do. */
class DockOps(
    val onPen: (key: String) -> Unit = {},
    /** New order, hidden tools or favourites; [save] false while a tile is still being dragged. */
    val onLayout: (DockLayout, save: Boolean) -> Unit = { _, _ -> },
    /** Size of the active pen while it is dragged; [save] on release. */
    val onPenSize: (Float, save: Boolean) -> Unit = { _, _ -> },
    val onSavePen: () -> Unit = {},
    val onRemovePen: (key: String) -> Unit = {},
    val onGrip: (stylus: Boolean, index: Int) -> Unit = { _, _ -> },
    val onOffset: (stylus: Boolean, PenOffset) -> Unit = { _, _ -> },
    val onGrips: (stylus: Boolean, PenGrips) -> Unit = { _, _ -> },
)

/** Which popover is open next to the dock. */
enum class DockPanel { TOOL, MORE }

/** The tool dock with its popovers, the "Ẩn" zone, the lifted tile and the size bubble. */
@Composable
fun EditorDock(
    ui: EditorUi, layout: DockLayout, pos: DockPos, fold: DockFold, bottomMargin: Dp, ops: DockOps,
    panel: DockPanel?, onPanel: (DockPanel?) -> Unit, onPos: (DockPos) -> Unit, onTool: (ToolSpec) -> Unit,
    toolPanel: @Composable () -> Unit,
) {
    val now by rememberUpdatedState(layout); val nowOps by rememberUpdatedState(ops)
    val lift = remember { TileLift({ now }, { l, save -> nowOps.onLayout(l, save) }) }
    val items = remember(layout) { DockItem.all(layout) }
    val active = ui.dockKey(layout)
    // Live size while the active pen is dragged: (finger in root, size).
    var sizing by remember { mutableStateOf<Pair<Offset, Float>?>(null) }
    val perE = with(LocalDensity.current) { EditorTokens.sizeDrag.toPx() }
    fun use(t: DockItem) {
        when {
            t.key == active && t.spec.hasPanel -> onPanel(if (panel == DockPanel.TOOL) null else DockPanel.TOOL)
            t.pen != null -> { onPanel(null); ops.onPen(t.key) }
            else -> { onPanel(null); onTool(t.spec) }
        }
    }
    val scope = rememberCoroutineScope(); val reduced = NoteriTheme.reducedMotion
    DockPlacement(pos, onPos, fold, bottomMargin = bottomMargin,
        beside = {
            if (lift.key != null) HideZone(lift, layout.canHide(lift.key!!))
            else Popover(panel) { p -> if (p == DockPanel.TOOL) toolPanel() else MorePanel(items.filter { it.key in layout.hidden }, active, { use(it) }) { ops.onLayout(layout.show(it.key), true) } }
        },
        over = { origin ->
            items.firstOrNull { it.key == lift.key }?.let { t -> DockSized { LiftedTile(t) { lift.finger - origin() } } }
            sizing?.let { (at, size) -> SizeBubble(size, ui.tool, ui.brushFor(ui.tool).argb) { at - origin() } }
        },
    ) { move, vertical ->
        LaunchedEffect(move) { snapshotFlow { move.dragging || lift.key != null }.collect { if (it) onPanel(null) } }
        DockSized { ToolDock(
            items = items.filter { it.key !in layout.hidden }, activeKey = active, flat = ui.ink.smooth, vertical = vertical,
            hasHidden = layout.hidden.isNotEmpty(), lift = lift, move = remember(move) { RootDrag(move::start, move::by, move::end) },
            onTap = { use(it) }, onMore = { onPanel(if (panel == DockPanel.MORE) null else DockPanel.MORE) }, onPlace = { move.onDrop(it) }, fold = fold,
            onCursor = { onPanel(null); onTool(CursorTool); fold.toggle(scope, pos.edge, move.box, reduced) },
            resize = { t ->
                if (t.pen == null) null else {
                    var from = Offset.Zero; var base = t.pen.size
                    RootDrag(
                        start = { at, _ -> from = at; base = t.pen.size; onPanel(null); sizing = at to base },
                        by = { at, _ ->
                            val d = if (vertical) at.x - from.x else from.y - at.y
                            val s = (base * exp(d / perE)).coerceIn(t.spec.minSize, t.spec.maxSize)
                            sizing = at to s; nowOps.onPenSize(s, false)
                        },
                        end = { sizing?.let { nowOps.onPenSize(it.second, true) }; sizing = null },
                    )
                }
            },
        ) }
    }
}

@Composable
private fun Popover(panel: DockPanel?, content: @Composable (DockPanel) -> Unit) {
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    val reduced = NoteriTheme.reducedMotion
    AnimatedVisibility(panel != null, enter = fadeIn(Motion.standard()) + if (reduced) fadeIn() else scaleIn(Motion.standard(), POP_FROM), exit = fadeOut(Motion.exit())) {
        // The empty pointer input keeps touches between the controls from reaching the page.
        Column(Modifier.surface(Shapes.card, flat = false).pointerInput(Unit) {}.verticalScroll(rememberScrollState()).padding(horizontal = Space.m, vertical = if (isCompactHeight()) Space.s else Space.m).testTag("dock-popover")) {
            last?.let { content(it) }
        }
    }
}

/** "Thêm": hidden tools. Tap = use, the plus puts it back in the dock. */
@Composable
private fun MorePanel(hidden: List<DockItem>, active: String, onUse: (DockItem) -> Unit, onShow: (DockItem) -> Unit) {
    val c = NoteriTheme.colors
    for (t in hidden) Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch), verticalAlignment = Alignment.CenterVertically) {
        val label = t.label()
        Row(Modifier.weight(1f).pressScale({ onUse(t) }, role = Role.Button), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Box(Modifier.size(EditorTokens.dockTile), contentAlignment = Alignment.Center) { TileFace(t, t.key == active) }
            Text(label, style = NoteriTheme.type.body, color = if (t.key == active) c.accent else c.ink)
        }
        PanelAction(stringResource(R.string.dock_show)) { onShow(t) }
    }
}

@Composable
private fun HideZone(lift: TileLift, allowed: Boolean) {
    val c = NoteriTheme.colors
    val over = lift.overHide && allowed
    Row(
        Modifier.onGloballyPositioned { if (allowed) lift.zone = it.boundsInRoot().let { r -> Rect(r.left, r.top, r.right, r.bottom) } else lift.zone = null }
            .heightIn(min = EditorTokens.hideZone).widthIn(min = EditorTokens.hideZone * 2).surface(Shapes.capsule, flat = false)
            .background(if (over) c.accent else Color.Transparent, Shapes.capsule).padding(horizontal = Space.xl).testTag("dock-hide"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(if (allowed) R.string.dock_hide else R.string.dock_keep_one), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold),
            color = if (over) c.onAccent else if (allowed) c.ink else c.ink2)
    }
}

@Composable
private fun LiftedTile(t: DockItem, at: () -> Offset) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.graphicsLayer { val p = at(); translationX = p.x - size.width / 2; translationY = p.y - size.height / 2; scaleX = LIFTED; scaleY = LIFTED }
                .size(EditorTokens.dockTile, EditorTokens.dockTileHeight).surface(Shapes.button, flat = false),
            contentAlignment = Alignment.Center,
        ) { TileFace(t, true) }
    }
}

/** The size being dragged, just above the finger. */
@Composable
private fun SizeBubble(size: Float, tool: ToolSpec, argb: Int, at: () -> Offset) {
    val c = NoteriTheme.colors
    val dot = EditorTokens.nibMin * 2 + (EditorTokens.swatchBig - EditorTokens.nibMin * 2) * tool.sizeShare(size)
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.graphicsLayer {
                val p = at(); val gap = EditorTokens.sizeBubbleGap.toPx()
                translationX = p.x - this.size.width / 2
                translationY = (p.y - this.size.height - gap).coerceAtLeast(0f)
            }.size(EditorTokens.sizeBubble).surface(Shapes.card, flat = false).padding(Space.s).testTag("dock-size"),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.size(dot).background(Color(argb), CircleShape).border(Sizes.hairline, c.ink2, CircleShape))
            }
            Text(String.format(VI, "%.1f", size), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.ink)
        }
    }
}

private val VI = java.util.Locale.forLanguageTag("vi-VN")
private const val POP_FROM = 0.96f
private const val LIFTED = 1.12f

/** "Cỡ thanh công cụ": the dock and everything in it is laid out a size smaller or larger, so no part needs to know. */
@Composable
private fun DockSized(content: @Composable () -> Unit) {
    val d = LocalDensity.current; val k = LocalUiPrefs.current.dockScale
    if (k == 1f) content() else CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale), content = content)
}
