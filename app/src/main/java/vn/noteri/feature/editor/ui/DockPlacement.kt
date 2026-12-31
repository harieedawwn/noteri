package vn.noteri.feature.editor.ui

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.drop
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material
import kotlin.math.max
import kotlin.math.min

/**
 * Puts the dock where [pos] says. While it is dragged ([DockMove]) it shrinks to a capsule under the finger and an
 * outline shows where it will land. [beside] sits next to the dock (tool popover, "Ẩn" zone); [over] covers the whole
 * area without taking touches (lifted tile, size bubble).
 */
@Composable
fun DockPlacement(
    pos: DockPos, onDrop: (DockPos) -> Unit, fold: DockFold, modifier: Modifier = Modifier, bottomMargin: Dp = EditorTokens.dockBottom,
    beside: @Composable () -> Unit = {}, over: @Composable (origin: () -> androidx.compose.ui.geometry.Offset) -> Unit = {},
    content: @Composable (DockMove, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val move = remember { DockMove(scope) }
    val d = LocalDensity.current
    val reduced = NoteriTheme.reducedMotion
    move.feel = remember(d, reduced) {
        with(d) { DockFeel(EditorTokens.dockEdgeZone.toPx(), EditorTokens.dockEdgeStick.toPx(), EditorTokens.dockFling.toPx(), EditorTokens.dockStill.toPx(), reduced) }
    }
    val margin = with(d) { EditorTokens.dockSideMargin.roundToPx() }
    val bottom = with(d) { bottomMargin.roundToPx() }
    val gap = with(d) { Space.s.roundToPx() }
    SideEffect {
        move.pos = pos
        move.onDrop = { p ->
            if (fold.at == null) onDrop(p)
            else { fold.moveTo(p); onDrop(DockMath.unfold(p, fold.small, if (p.vertical) fold.column else fold.row, move.box, margin, bottom)) }
        }
    }
    val panelMax = with(d) { EditorTokens.dockPanelWidth.roundToPx() }
    // Size of the resting dock, lying down (long × thick): the outline needs it for either direction.
    var lying by remember { mutableStateOf(IntSize.Zero) }
    val xy = remember { IntArray(2) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { snapshotFlow { if (move.dragging) move.landing.edge else null }.drop(1).collect { if (it != null) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) } }

    Layout(
        contents = listOf(
            { if (move.dragging && lying != IntSize.Zero) Outline(move, lying, margin, bottom) },
            { Box { content(move, pos.vertical) } },
            { Box { beside() } },
            { if (move.lifted) DragCapsule() },
            { over { move.origin } },
        ),
        modifier = modifier.fillMaxSize().onGloballyPositioned { move.origin = it.positionInRoot(); move.box = it.size },
    ) { (outline, dock, panel, capsule, top), c ->
        val w = c.maxWidth; val h = c.maxHeight
        val p = dock.first().measure(Constraints(maxWidth = (w - 2 * margin).coerceAtLeast(0), maxHeight = (h - 2 * margin).coerceAtLeast(0)))
        val size = if (pos.vertical) IntSize(p.height, p.width) else IntSize(p.width, p.height)
        if (size != lying) lying = size
        // The lone cursor; turning the screen may have put the dock on another edge meanwhile.
        fun lone(at: DockPos) = DockMath.place(if (at.edge == pos.edge) at else pos, fold.small.width, fold.small.height, w, h, margin, bottom, xy)
        val folded = fold.at
        var fromX = 0; var fromY = 0
        if (!fold.tiles && folded != null) lone(folded)
        else {
            fold.last?.let { lone(it); fromX = xy[0]; fromY = xy[1] }
            DockMath.place(pos, p.width, p.height, w, h, margin, bottom, xy)
            fold.homeX = xy[0]; fold.homeY = xy[1]
            if (fold.last == null) { fromX = xy[0]; fromY = xy[1] }
            fromX -= xy[0]; fromY -= xy[1]
        }
        val dx = xy[0]; val dy = xy[1]
        val roomW = if (pos.vertical) w - p.width - gap - 2 * margin else w - 2 * margin
        val roomH = when (pos.edge) { -1, 1 -> h - 2 * margin; DockPos.FLOAT -> max(dy, h - dy - p.height) - gap - margin; else -> h - p.height - gap - bottom - margin }
        val side = panel.first().measure(Constraints(maxWidth = min(panelMax, roomW).coerceAtLeast(0), maxHeight = roomH.coerceAtLeast(0)))
        val full = Constraints.fixed(w, h)
        val lines = outline.map { it.measure(full) }; val tops = top.map { it.measure(full) }
        val cap = capsule.map { it.measure(Constraints()) }
        layout(w, h) {
            lines.forEach { it.place(0, 0) }
            p.placeWithLayer(dx, dy) {
                val s = move.shrink.value; val f = fold.progress.value
                translationX = fromX * f; translationY = fromY * f
                if (s != 0f) {
                    val k = 1f + (EditorTokens.dockCapsule.toPx() / max(p.width, p.height) - 1f) * s
                    scaleX = k; scaleY = k; alpha = (1f - s * 1.4f).coerceIn(0f, 1f)
                    translationX = (move.finger.x - dx - p.width / 2f) * s; translationY = (move.finger.y - dy - p.height / 2f) * s
                }
            }
            if (side.width > 0 && side.height > 0) {
                DockMath.beside(pos, dx, dy, p.width, p.height, side.width, side.height, w, h, gap, margin, xy)
                side.place(xy[0], xy[1])
            }
            cap.forEach { q ->
                q.placeWithLayer(0, 0) {
                    val s = move.shrink.value
                    alpha = ((s - CAPSULE_FROM) / (1f - CAPSULE_FROM)).coerceIn(0f, 1f)
                    val fx = move.finger.x; val fy = move.finger.y
                    translationX = dx + p.width / 2f + (fx - dx - p.width / 2f) * s - q.width / 2f
                    translationY = dy + p.height / 2f + (fy - dy - p.height / 2f) * s - q.height / 2f
                }
            }
            tops.forEach { it.place(0, 0) }
        }
    }
}

/** Soft outline of the dock at its landing place. */
@Composable
private fun Outline(move: DockMove, lying: IntSize, margin: Int, bottom: Int) {
    val c = NoteriTheme.colors
    val land = move.landing
    val box = move.box
    val w = min(if (land.vertical) lying.height else lying.width, box.width - 2 * margin)
    val h = min(if (land.vertical) lying.width else lying.height, box.height - 2 * margin)
    val out = remember { IntArray(2) }
    DockMath.place(land, w, h, box.width, box.height, margin, bottom, out)
    val spec = if (NoteriTheme.reducedMotion) Motion.standard<Int>(0) else Motion.settle()
    // Slides along an edge; a new edge starts fresh there.
    androidx.compose.runtime.key(land.edge) {
        val x by animateIntAsState(out[0], spec, label = "x"); val y by animateIntAsState(out[1], spec, label = "y")
        val d = LocalDensity.current
        val shape = RoundedCornerShape(EditorTokens.dockRadius)
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.graphicsLayer { translationX = x.toFloat(); translationY = y.toFloat() }
                .size(with(d) { w.toDp() }, with(d) { h.toDp() })
                .background(c.accent.copy(alpha = OUTLINE_FILL), shape).border(Sizes.ring, c.accent.copy(alpha = OUTLINE_LINE), shape)
                .testTag("dock-landing"))
        }
    }
}

@Composable
private fun DragCapsule() {
    Box(Modifier.size(EditorTokens.dockCapsule, EditorTokens.dockCapsuleHeight).material(Shapes.capsule), contentAlignment = Alignment.Center) {
        Icon(vn.noteri.core.design.ToolIcons.Cursor, null, tint = NoteriTheme.colors.accent, modifier = Modifier.size(Sizes.iconSmall))
    }
}

private const val CAPSULE_FROM = 0.4f
private const val OUTLINE_FILL = 0.08f
private const val OUTLINE_LINE = 0.45f
