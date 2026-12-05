package vn.noteri.feature.editor.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.EditorTokens

/** Pure placement maths of the dock (unit-tested): where it sits for a [DockPos], and which [DockPos] a drop means. */
object DockMath {
    /** Top-left of a dock of [w]×[h] inside a [boxW]×[boxH] area with [margin] px of room, [bottomMargin] under a bottom dock. */
    fun place(pos: DockPos, w: Int, h: Int, boxW: Int, boxH: Int, margin: Int, bottomMargin: Int, out: IntArray) {
        when (pos.edge) {
            -1 -> { out[0] = margin; out[1] = (pos.frac * boxH - h / 2f).toInt() }
            1 -> { out[0] = boxW - w - margin; out[1] = (pos.frac * boxH - h / 2f).toInt() }
            else -> { out[0] = (pos.frac * boxW - w / 2f).toInt(); out[1] = boxH - h - bottomMargin }
        }
        out[0] = out[0].coerceIn(margin, (boxW - w - margin).coerceAtLeast(margin))
        out[1] = out[1].coerceIn(margin, (boxH - h - margin).coerceAtLeast(margin))
    }

    /** The dock's centre ([cx],[cy]) when dropped: near a side = a vertical dock there, otherwise the bottom. */
    fun drop(cx: Float, cy: Float, boxW: Int, boxH: Int): DockPos {
        val fx = (cx / boxW).coerceIn(0f, 1f)
        val fy = (cy / boxH).coerceIn(0.05f, 0.95f)
        return when {
            fx < SIDE_ZONE -> DockPos(-1, fy)
            fx > 1f - SIDE_ZONE -> DockPos(1, fy)
            else -> DockPos(0, fx)
        }
    }

    const val SIDE_ZONE = 0.22f
}

/**
 * Puts the dock where [pos] says and lets the cursor button drag it. [content] gets the move handle and whether the
 * dock is vertical; on drop [onDrop] reports the new position.
 */
@Composable
fun DockPlacement(
    pos: DockPos, onDrop: (DockPos) -> Unit, modifier: Modifier = Modifier, bottomMargin: androidx.compose.ui.unit.Dp = EditorTokens.dockBottom, content: @Composable (DockMove, Boolean) -> Unit) {
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    val geom = remember { IntArray(8) }   // w, h, boxW, boxH, x, y
    val margin = with(LocalDensity.current) { EditorTokens.dockSideMargin.roundToPx() }
    val bottom = with(LocalDensity.current) { bottomMargin.roundToPx() }
    val drop by rememberUpdatedState(onDrop)
    val move = remember {
        DockMove(
            start = { dx = 0f; dy = 0f },
            by = { x, y -> dx += x; dy += y },
            end = {
                val cx = geom[4] + dx + geom[0] / 2f; val cy = geom[5] + dy + geom[1] / 2f
                dx = 0f; dy = 0f
                if (geom[2] > 0 && geom[3] > 0) drop(DockMath.drop(cx, cy, geom[2], geom[3]))
            },
        )
    }
    val xy = remember { IntArray(2) }
    Layout(content = { content(move, pos.edge != 0) }, modifier = modifier.fillMaxSize()) { measurables, c ->
        val p = measurables.first().measure(Constraints(maxWidth = c.maxWidth - 2 * margin, maxHeight = c.maxHeight - 2 * margin))
        layout(c.maxWidth, c.maxHeight) {
            DockMath.place(pos, p.width, p.height, c.maxWidth, c.maxHeight, margin, bottom, xy)
            geom[0] = p.width; geom[1] = p.height; geom[2] = c.maxWidth; geom[3] = c.maxHeight; geom[4] = xy[0]; geom[5] = xy[1]
            p.place((xy[0] + dx).toInt(), (xy[1] + dy).toInt())
        }
    }
}
