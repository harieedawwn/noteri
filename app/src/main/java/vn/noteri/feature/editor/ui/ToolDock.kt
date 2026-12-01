package vn.noteri.feature.editor.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import vn.noteri.feature.editor.tools.ToolSpec
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Floating material tool dock (DESIGN.md "Editor"): tools, a divider and the current colour. Tapping the selected
 * tool or the swatch opens the colour/size sheet. While drawing it collapses to a pill with the current tool.
 * On tablets a horizontal drag moves it to the left or right edge ([onDragEdge] gets −1, 0 or +1).
 */
@Composable
fun ToolDock(
    tools: List<ToolSpec>,
    selected: ToolSpec,
    color: Color?,
    collapsed: Boolean,
    onSelect: (ToolSpec) -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
    onDragEdge: ((Int) -> Unit)? = null,
) {
    val reduced = NoteriTheme.reducedMotion
    val shape = RoundedCornerShape(EditorTokens.dockRadius)
    val drag = if (onDragEdge == null) Modifier else Modifier.pointerInput(Unit) {
        var total = 0f
        detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
            onDragEdge(if (total < -size.width / 2f) -1 else if (total > size.width / 2f) 1 else 0)
        }) { _, d -> total += d }
    }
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
            Row(
                Modifier.then(drag).material(shape).padding(EditorTokens.dockPad),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Tools scroll sideways when they do not fit (360dp); the colour swatch stays put.
                val scroll = rememberScrollState()
                val tileWpx = with(androidx.compose.ui.platform.LocalDensity.current) { EditorTokens.dockTile.roundToPx() }
                val index = tools.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
                androidx.compose.runtime.LaunchedEffect(index) {
                    val to = (index * tileWpx - tileWpx).coerceAtLeast(0)
                    if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
                }
                Row(Modifier.weight(1f, fill = false).horizontalScroll(scroll)) {
                    for (t in tools) ToolTile(t, t.id == selected.id, reduced) { if (t.id == selected.id) onOptions() else onSelect(t) }
                }
                if (color != null) {
                    Box(Modifier.padding(horizontal = Space.s).width(Sizes.hairline).height(EditorTokens.dockDivider)
                        .background(NoteriTheme.colors.line))
                    Swatch(color, onOptions)
                }
            }
        }
    }
}

@Composable
private fun ToolTile(t: ToolSpec, on: Boolean, reduced: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val lift by animateFloatAsState(if (on && !reduced) 1f else 0f, Motion.standard(), label = "lift")
    val label = stringResource(t.label)
    Box(
        Modifier
            .graphicsLayer { translationY = -lift * EditorTokens.dockLift.toPx() }
            .size(EditorTokens.dockTile, EditorTokens.dockTileHeight)
            .background(if (on) c.surface2 else Color.Transparent, RoundedCornerShape(EditorTokens.dockTileRadius))
            .pressScale(onClick, role = Role.Button)
            .semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Icon(t.icon, null, tint = if (on) c.accent else c.ink, modifier = Modifier.size(Sizes.icon))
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
