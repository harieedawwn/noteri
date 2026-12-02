package vn.noteri.feature.editor.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.material
import vn.noteri.feature.editor.tools.CursorTool
import vn.noteri.feature.editor.tools.ToolSpec

/** What the cursor button reports while it is long-pressed and dragged to move the dock. */
class DockMove(val start: () -> Unit, val by: (Float, Float) -> Unit, val end: () -> Unit)

/**
 * Floating material tool dock (DESIGN.md "Editor"): the cursor first, then the tools, a divider and the current colour.
 * Tapping the selected tool or the swatch opens its popup; tapping the selected cursor collapses the dock to that one
 * button ([compact]). While drawing it shrinks to a pill. Long-press + drag on the cursor moves it ([move]);
 * [vertical] lays it out as a column when it sits on the left or right edge.
 */
@Composable
fun ToolDock(
    tools: List<ToolSpec>,
    selected: ToolSpec,
    color: Color?,
    compact: Boolean,
    collapsed: Boolean,
    vertical: Boolean,
    onSelect: (ToolSpec) -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
    dotFor: (ToolSpec) -> Color? = { null },
    move: DockMove? = null,
) {
    val reduced = NoteriTheme.reducedMotion
    val shape = RoundedCornerShape(EditorTokens.dockRadius)
    AnimatedContent(
        targetState = collapsed, modifier = modifier,
        transitionSpec = { fadeIn(Motion.standard()) togetherWith fadeOut(Motion.exit()) }, label = "dock",
    ) { pill ->
        if (pill) {
            Box(
                Modifier.material(Shapes.capsule).height(EditorTokens.pillHeight).padding(horizontal = Space.l),
                contentAlignment = Alignment.Center,
            ) {
                Icon(selected.icon, stringResource(selected.label), tint = NoteriTheme.colors.accent, modifier = Modifier.size(Sizes.iconSmall))
            }
        } else {
            val grow = if (reduced) Modifier else Modifier.animateContentSize(Motion.settle())
            val scroll = rememberScrollState()
            val tilePx = with(LocalDensity.current) { (if (vertical) EditorTokens.dockTileHeight else EditorTokens.dockTile).roundToPx() }
            val index = tools.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
            LaunchedEffect(index, vertical) {
                val to = (index * tilePx - tilePx).coerceAtLeast(0)
                if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
            }
            val items: @Composable () -> Unit = {
                for (t in tools) {
                    val cursor = t.id == CursorTool.id
                    AnimatedVisibility(
                        visible = cursor || !compact,
                        enter = if (reduced) fadeIn(Motion.standard(0)) else fadeIn(Motion.standard()) + scaleIn(Motion.standard(), 0.6f),
                        exit = if (reduced) fadeOut(Motion.exit(0)) else fadeOut(Motion.exit()) + scaleOut(Motion.exit(), 0.6f),
                    ) {
                        ToolTile(t, t.id == selected.id, reduced, dotFor(t), if (cursor) move else null) {
                            if (t.id == selected.id && !cursor) onOptions() else onSelect(t)
                        }
                    }
                }
            }
            val divider = @Composable {
                Box((if (vertical) Modifier.padding(vertical = Space.s).height(Sizes.hairline).width(EditorTokens.dockDivider)
                else Modifier.padding(horizontal = Space.s).width(Sizes.hairline).height(EditorTokens.dockDivider)).background(NoteriTheme.colors.line))
            }
            val showColor = color != null && !compact
            if (vertical) Column(
                Modifier.material(shape).then(grow).padding(EditorTokens.dockPad), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Tools scroll when they do not fit; the colour swatch stays put.
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) { items() }
                if (showColor) { divider(); Swatch(color!!, onOptions) }
            } else Row(
                Modifier.material(shape).then(grow).padding(EditorTokens.dockPad), verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f, fill = false).horizontalScroll(scroll)) { items() }
                if (showColor) { divider(); Swatch(color!!, onOptions) }
            }
        }
    }
}

@Composable
private fun ToolTile(t: ToolSpec, on: Boolean, reduced: Boolean, dot: Color?, move: DockMove?, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val lift by animateFloatAsState(if (on && !reduced) 1f else 0f, Motion.standard(), label = "lift")
    val label = stringResource(t.label)
    val drag = if (move == null) Modifier else Modifier.pointerInput(Unit) {
        detectDragGesturesAfterLongPress(
            onDragStart = { move.start() }, onDragEnd = { move.end() }, onDragCancel = { move.end() },
        ) { change, amount -> change.consume(); move.by(amount.x, amount.y) }
    }
    Box(
        Modifier
            .graphicsLayer { translationY = -lift * EditorTokens.dockLift.toPx() }
            .size(EditorTokens.dockTile, EditorTokens.dockTileHeight)
            .background(if (on) c.surface2 else Color.Transparent, RoundedCornerShape(EditorTokens.dockTileRadius))
            .then(drag)
            .pressScale(onClick, role = Role.Button)
            .semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Icon(t.icon, null, tint = if (on) c.accent else c.ink, modifier = Modifier.size(Sizes.icon))
        if (dot != null) Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = Space.xs).size(EditorTokens.dockDot)
                .background(dot, CircleShape).border(Sizes.hairline, c.ink2, CircleShape),
        )
    }
}

@Composable
private fun Swatch(color: Color, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val label = stringResource(R.string.editor_color)
    Box(
        Modifier.size(Sizes.touchMin).pressScale(onClick, role = Role.Button).semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(EditorTokens.swatch).border(EditorTokens.swatchRing, c.surface, CircleShape)
            .padding(EditorTokens.swatchRing).background(color, CircleShape).border(Sizes.hairline, c.ink2, CircleShape))
    }
}
