package vn.noteri.feature.editor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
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
 * Floating material tool dock (DESIGN.md "Editor"): the cursor first, then the favourite pens and tools in the user's
 * order, "Thêm" when some are hidden, and the grip. Tapping the active tile opens its popover; tapping the selected
 * cursor collapses the dock ([compact]). The grip drags the dock at once, the cursor after a long-press ([move]).
 * Other tiles are picked up with a long-press ([lift]). [vertical] = a column on the left or right edge; [flat] drops
 * the shadow ("Chế độ mượt": no blurred layer over the ink surface).
 */
@Composable
fun ToolDock(
    items: List<DockItem>, activeKey: String, compact: Boolean, flat: Boolean, vertical: Boolean, hasHidden: Boolean,
    lift: TileLift, move: RootDrag, onTap: (DockItem) -> Unit, onMore: () -> Unit, onPlace: (DockPos) -> Unit,
    resize: (DockItem) -> RootDrag?, modifier: Modifier = Modifier,
) {
    val reduced = NoteriTheme.reducedMotion
    val grow = if (reduced) Modifier else Modifier.animateContentSize(Motion.settle())
    val scroll = rememberScrollState()
    val short = isCompactHeight()
    val tilePx = with(LocalDensity.current) { (if (short) EditorTokens.dockTileCompact else if (vertical) EditorTokens.dockTileHeight else EditorTokens.dockTile).toPx() }
    val index = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    LaunchedEffect(activeKey, vertical) {
        val to = (index * tilePx - tilePx).coerceAtLeast(0f).toInt()
        if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
    }
    if (lift.key != null) LaunchedEffect(Unit) { lift.edgeScroll(scroll, tilePx) }
    val tiles: @Composable () -> Unit = {
        for (t in items) key(t.key) {
            val cursor = t.spec.id == CursorTool.id
            AnimatedVisibility(
                visible = cursor || !compact,
                modifier = if (cursor) Modifier else Modifier.liftTarget(lift, t.key, reduced),
                enter = if (reduced) fadeIn(Motion.standard(0)) else fadeIn(Motion.standard()) + scaleIn(Motion.standard(), 0.6f),
                exit = if (reduced) fadeOut(Motion.exit(0)) else fadeOut(Motion.exit()) + scaleOut(Motion.exit(), 0.6f),
            ) {
                val on = t.key == activeKey
                DockTile(t, on, vertical, reduced, if (cursor) move else lift.drag(t.key, vertical), if (on) resize(t) else null) { onTap(t) }
            }
        }
    }
    // Outside the scrolling strip, so it is always in reach.
    val more: @Composable () -> Unit = { if (hasHidden && !compact) MoreTile(items.none { it.key == activeKey }, vertical, onMore) }
    val shape = RoundedCornerShape(EditorTokens.dockRadius)
    // The empty pointer input keeps touches on the dock's own padding away from the page below.
    val base = modifier.surface(shape, flat).pointerInput(Unit) {}.then(grow).padding(EditorTokens.dockPad)
    val strip = Modifier.onGloballyPositioned { lift.view = it.boundsInRoot() }
    if (vertical) Column(base, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(strip.weight(1f, fill = false).edgeFade(scroll, vertical = true).verticalScroll(scroll)) { tiles() }
        more()
        Grip(true, move, onPlace)
    } else Row(base, verticalAlignment = Alignment.CenterVertically) {
        Row(strip.weight(1f, fill = false).edgeFade(scroll).horizontalScroll(scroll)) { tiles() }
        more()
        Grip(false, move, onPlace)
    }
}

@Composable
private fun DockTile(t: DockItem, on: Boolean, vertical: Boolean, reduced: Boolean, lift: RootDrag, resize: RootDrag?, onTap: () -> Unit) {
    val c = NoteriTheme.colors
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && !reduced) Motion.PRESS_SCALE else 1f, Motion.standard(Motion.PRESS_MS), label = "press")
    val label = t.label()
    TileBox(on, label, Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
        .tileGestures(vertical, lift, resize, { pressed = it }, { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }, onTap)) {
        TileFace(t, if (on) c.accent else c.ink)
    }
}

/** What a tile shows: a pen tip or the tool's icon. Also used by the lifted tile and "Thêm". */
@Composable
fun TileFace(t: DockItem, tint: Color) {
    if (t.pen != null) PenNib(t.pen, Modifier.size(EditorTokens.dockTileCompact))
    else Icon(t.spec.icon, null, tint = tint, modifier = Modifier.size(Sizes.icon))
}

@Composable
private fun TileBox(on: Boolean, label: String, modifier: Modifier, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    val up by animateFloatAsState(if (on && !NoteriTheme.reducedMotion) 1f else 0f, Motion.standard(), label = "lift")
    Box(
        Modifier
            .then(if (isCompactHeight()) Modifier.size(EditorTokens.dockTileCompact) else Modifier.size(EditorTokens.dockTile, EditorTokens.dockTileHeight))
            .then(modifier)
            .graphicsLayer { translationY = -up * EditorTokens.dockLift.toPx() }
            .background(if (on) c.surface2 else Color.Transparent, RoundedCornerShape(EditorTokens.dockTileRadius))
            .then(if (on) Modifier.border(Sizes.ring, c.accent, RoundedCornerShape(EditorTokens.dockTileRadius)) else Modifier)
            .semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun MoreTile(on: Boolean, vertical: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val none = remember { RootDrag({ _, _ -> }, { _, _ -> }, {}) }
    TileBox(on, stringResource(R.string.dock_more), Modifier.tileGestures(vertical, none, null, {}, {}, onClick)) {
        Icon(NoteriIcons.More, null, tint = if (on) c.accent else c.ink, modifier = Modifier.size(Sizes.icon))
    }
}

/** Two rows of dots: drag to move the dock. Screen readers get one action per edge instead. */
@Composable
private fun Grip(vertical: Boolean, move: RootDrag, onPlace: (DockPos) -> Unit) {
    val dot = NoteriTheme.colors.ink2
    val label = stringResource(R.string.dock_grip)
    val places = listOf(R.string.dock_to_bottom to 0, R.string.dock_to_top to DockPos.TOP, R.string.dock_to_left to -1, R.string.dock_to_right to 1)
        .map { (l, e) -> CustomAccessibilityAction(stringResource(l)) { onPlace(DockPos(e)); true } }
    val along = EditorTokens.dockGrip; val across = if (isCompactHeight()) EditorTokens.dockTileCompact else EditorTokens.dockTile
    Canvas(
        (if (vertical) Modifier.width(across).height(along) else Modifier.width(along).height(across))
            .gripDrag(move).semantics { contentDescription = label; customActions = places },
    ) {
        val r = EditorTokens.dockGripDot.toPx() / 2; val step = Space.s.toPx()
        // The touch target is a full tile; the dots sit at its outer end.
        val shift = EditorTokens.dockGripInset.toPx(); val mid = center + if (vertical) Offset(0f, shift) else Offset(shift, 0f)
        for (i in -1..1) for (j in 0..1) {
            val a = i * step; val b = (j - 0.5f) * step
            drawCircle(dot, r, mid + if (vertical) Offset(a, b) else Offset(b, a))
        }
    }
}

/** The dock's material; [flat] skips the shadow (a blurred layer over the SurfaceView costs a recomposite per frame). */
@Composable
fun Modifier.surface(shape: androidx.compose.ui.graphics.Shape, flat: Boolean): Modifier {
    if (!flat) return material(shape)
    val c = NoteriTheme.colors
    return background(c.materialOpaque, shape).background(c.material, shape).border(Sizes.hairline, c.materialBorder, shape)
}
