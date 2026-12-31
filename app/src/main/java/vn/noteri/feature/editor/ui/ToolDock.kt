package vn.noteri.feature.editor.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.design.material
import vn.noteri.feature.editor.tools.CursorTool

/**
 * Floating tool dock (docs/spec/v6/design.md "Dock"): the cursor in its tinted circle first, then the favourite pens and
 * tools in the user's order, "Thêm" when some are hidden. A tap picks a tool; the active tile opens its popover.
 * The cursor is also the handle: dragging it moves the dock at once ([move]). Other tiles are picked up with a
 * long-press ([lift]). Tapping the cursor folds the dock into it and opens it again ([fold]). [vertical] = a column on the left or right edge; [flat] drops the shadow ("Chế độ mượt").
 */
@Composable
fun ToolDock(
    items: List<DockItem>, activeKey: String, flat: Boolean, vertical: Boolean, hasHidden: Boolean,
    lift: TileLift, move: RootDrag, onTap: (DockItem) -> Unit, onMore: () -> Unit, onPlace: (DockPos) -> Unit,
    resize: (DockItem) -> RootDrag?, fold: DockFold, onCursor: () -> Unit, modifier: Modifier = Modifier,
) {
    val reduced = NoteriTheme.reducedMotion
    val scroll = rememberScrollState()
    val short = isCompactHeight()
    val tilePx = with(LocalDensity.current) { (if (short) EditorTokens.dockTileCompact else if (vertical) EditorTokens.dockTileHeight else EditorTokens.dockTile).toPx() }
    val rest = items.filter { it.spec.id != CursorTool.id }
    val index = rest.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    LaunchedEffect(activeKey, vertical) {
        val to = (index * tilePx - tilePx).coerceAtLeast(0f).toInt()
        if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
    }
    if (lift.key != null) LaunchedEffect(Unit) { lift.edgeScroll(scroll, tilePx) }
    val handle: @Composable () -> Unit = {
        items.firstOrNull { it.spec.id == CursorTool.id }?.let { t -> CursorHandle(t, t.key == activeKey, fold.at != null, move, onPlace, onCursor) }
    }
    val tiles: @Composable () -> Unit = {
        for (t in rest) key(t.key) {
            val on = t.key == activeKey
            Box(Modifier.liftTarget(lift, t.key, reduced)) {
                DockTile(t, on, vertical, reduced, lift.drag(t.key, vertical), if (on) resize(t) else null) { onTap(t) }
            }
        }
    }
    // Outside the scrolling strip, so it is always in reach.
    val more: @Composable () -> Unit = { if (hasHidden) MoreTile(items.none { it.key == activeKey }, vertical, onMore) }
    val shape = remember(fold) { DockShape(fold) }
    with(LocalDensity.current) {
        val pad = 2 * EditorTokens.dockPad.roundToPx(); val gap = Space.xs.roundToPx(); val n = rest.size + if (hasHidden) 1 else 0
        val tw = (if (short) EditorTokens.dockTileCompact else EditorTokens.dockTile).roundToPx()
        val th = (if (short) EditorTokens.dockTileCompact else EditorTokens.dockTileHeight).roundToPx()
        SideEffect { fold.small = IntSize(tw + pad, th + pad); fold.row = IntSize(tw * (n + 1) + gap + pad, th + pad); fold.column = IntSize(tw + pad, th * (n + 1) + gap + pad) }
    }
    // The empty pointer input keeps touches on the dock's own padding away from the page below.
    val base = modifier.testTag("dock").surface(shape, flat).graphicsLayer { clip = fold.progress.value > 0f; this.shape = shape }.pointerInput(Unit) {}.padding(EditorTokens.dockPad)
    val fade = Modifier.graphicsLayer { alpha = (1f - fold.progress.value * TILES_FADE).coerceIn(0f, 1f) }
    val strip = Modifier.onGloballyPositioned { lift.view = it.boundsInRoot() }
    if (vertical) Column(base, horizontalAlignment = Alignment.CenterHorizontally) {
        handle()
        if (fold.tiles) {
            Spacer(Modifier.height(Space.xs))
            Column(strip.weight(1f, fill = false).then(fade).edgeFade(scroll, vertical = true).verticalScroll(scroll)) { tiles() }
            Box(fade) { more() }
        }
    } else Row(base, verticalAlignment = Alignment.CenterVertically) {
        handle()
        if (fold.tiles) {
            Spacer(Modifier.width(Space.xs))
            Row(strip.weight(1f, fill = false).then(fade).edgeFade(scroll).horizontalScroll(scroll)) { tiles() }
            Box(fade) { more() }
        }
    }
}

/** The cursor: always a circle, softly tinted so it reads as the dock's handle, solid while it is the active tool. */
@Composable
private fun CursorHandle(t: DockItem, on: Boolean, folded: Boolean, move: RootDrag, onPlace: (DockPos) -> Unit, onTap: () -> Unit) {
    val c = NoteriTheme.colors
    val label = t.label()
    val places = listOf(R.string.dock_to_bottom to 0, R.string.dock_to_top to DockPos.TOP, R.string.dock_to_left to -1, R.string.dock_to_right to 1)
        .map { (l, e) -> CustomAccessibilityAction(stringResource(l)) { onPlace(DockPos(e)); true } }
    Box(
        (if (isCompactHeight()) Modifier.size(EditorTokens.dockTileCompact) else Modifier.size(EditorTokens.dockTile, EditorTokens.dockTileHeight)).handleDrag(move, onTap)
            .semantics { contentDescription = label; selected = on; role = Role.Button; onClick { onTap(); true }
                if (folded) expand { onTap(); true } else collapse { onTap(); true }
                customActions = places },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(EditorTokens.dockHandle).background(if (on) c.accent else c.accent.copy(alpha = HANDLE_TINT), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(t.spec.icon, null, tint = if (on) c.onAccent else c.ink, modifier = Modifier.size(Sizes.icon)) }
    }
}

@Composable
private fun DockTile(t: DockItem, on: Boolean, vertical: Boolean, reduced: Boolean, lift: RootDrag, resize: RootDrag?, onTap: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && !reduced) Motion.PRESS_SCALE else 1f, Motion.standard(Motion.PRESS_MS), label = "press")
    TileBox(on, t.label(), Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
        .tileGestures(vertical, lift, resize, { pressed = it }, { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }, onTap)) {
        TileFace(t, on)
    }
}

/** What a tile shows: the tool's solid icon; a pen adds a bar in its ink colour, as thick as it writes. */
@Composable
fun TileFace(t: DockItem, on: Boolean) {
    val c = NoteriTheme.colors
    val tint = if (on) c.ink else c.ink.copy(alpha = REST_ALPHA)
    if (t.pen == null) { Icon(t.spec.icon, null, tint = tint, modifier = Modifier.size(EditorTokens.dockIcon)); return }
    val ink = Color(t.pen.argb)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EditorTokens.inkBarGap)) {
        Icon(t.spec.icon, null, tint = tint, modifier = Modifier.size(EditorTokens.dockIcon))
        val thick = EditorTokens.inkBarMin + (EditorTokens.inkBarMax - EditorTokens.inkBarMin) * t.spec.sizeShare(t.pen.size)
        Box(Modifier.size(EditorTokens.inkBarWidth, EditorTokens.inkBarMax), contentAlignment = Alignment.Center) {
            Box(Modifier.size(EditorTokens.inkBarWidth, thick).background(ink, CircleShape).border(Sizes.hairline, c.ink.copy(alpha = BAR_EDGE), CircleShape))
        }
    }
}

/** One slot; the active one stands on a rounded square strong enough to find without looking for it. */
@Composable
private fun TileBox(on: Boolean, label: String, modifier: Modifier, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    val show by animateFloatAsState(if (on) 1f else 0f, Motion.standard(if (NoteriTheme.reducedMotion) 0 else Motion.SHORT_MS), label = "select")
    Box(
        Modifier
            .then(if (isCompactHeight()) Modifier.size(EditorTokens.dockTileCompact) else Modifier.size(EditorTokens.dockTile, EditorTokens.dockTileHeight))
            .then(modifier)
            .drawBehind {
                if (show == 0f) return@drawBehind
                val inset = EditorTokens.selectInset.toPx(); val r = CornerRadius(EditorTokens.dockTileRadius.toPx())
                val at = androidx.compose.ui.geometry.Offset(inset, inset)
                val s = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset)
                drawRoundRect(c.accent.copy(alpha = SELECT_FILL * show), at, s, r)
                drawRoundRect(c.accent.copy(alpha = show), at, s, r, style = androidx.compose.ui.graphics.drawscope.Stroke(Sizes.ring.toPx()))
            }
            .semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun MoreTile(on: Boolean, vertical: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val none = remember { RootDrag({ _, _ -> }, { _, _ -> }, {}) }
    TileBox(on, stringResource(R.string.dock_more), Modifier.tileGestures(vertical, none, null, {}, {}, onClick)) {
        Icon(NoteriIcons.More, null, tint = if (on) c.ink else c.ink2, modifier = Modifier.size(Sizes.icon))
    }
}

/** The dock's material; [flat] skips the shadow (a blurred layer over the SurfaceView costs a recomposite per frame). */
@Composable
fun Modifier.surface(shape: androidx.compose.ui.graphics.Shape, flat: Boolean): Modifier {
    if (!flat) return material(shape)
    val c = NoteriTheme.colors
    return background(c.materialOpaque, shape).background(c.material, shape).border(Sizes.hairline, c.materialBorder, shape)
}

private const val HANDLE_TINT = 0.2f
/** The tiles are gone after 1/this of the fold, before the outline reaches the last of them. */
private const val TILES_FADE = 1.2f
private const val SELECT_FILL = 0.3f
private const val REST_ALPHA = 0.72f
private const val BAR_EDGE = 0.45f
