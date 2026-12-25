package vn.noteri.feature.editor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import vn.noteri.R
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.FavPen
import vn.noteri.core.design.Motion
import vn.noteri.feature.editor.tools.CursorTool
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.tools.ToolSpec

/** One dock tile: a tool, or a favourite pen ([pen]). [number] ≥ 2 tells pens of the same kind apart for screen readers. */
data class DockItem(val key: String, val spec: ToolSpec, val pen: FavPen? = null, val number: Int = 1) {
    @Composable
    fun label(): String = stringResource(spec.label).let { if (number > 1) stringResource(R.string.dock_pen_n, it, number) else it }

    companion object {
        /** Every tile of [layout] in order, the cursor first. */
        fun all(layout: DockLayout): List<DockItem> {
            val count = HashMap<String, Int>()
            return listOf(DockItem(CursorTool.id, CursorTool)) + layout.order.map { k ->
                val pen = layout.pen(k) ?: return@map DockItem(k, ToolRegistry.byId(k))
                val spec = ToolRegistry.forInk(pen.tool)
                DockItem(k, spec, pen, count.merge(spec.id, 1, Int::plus)!!)
            }
        }
    }
}

/** Long-press a tile = pick it up: dragging along the dock reorders, dropping on the "Ẩn" zone hides. */
@Stable
class TileLift(private val layout: () -> DockLayout, private val onLayout: (DockLayout, save: Boolean) -> Unit) {
    var key by mutableStateOf<String?>(null); private set
    /** Finger in root px. */
    var finger by mutableStateOf(Offset.Zero); private set
    var overHide by mutableStateOf(false); private set
    private val tiles = HashMap<String, Rect>()
    /** The "Ẩn" zone in root px, while it is shown. */
    var zone: Rect? = null
    private var vertical = false

    fun drag(tile: String, vertical: Boolean) = RootDrag(
        start = { at, _ -> this.vertical = vertical; key = tile; finger = at; overHide = false },
        by = { at, _ -> finger = at; track() },
        end = { cancelled ->
            val l = layout()
            onLayout(if (overHide && !cancelled) l.hide(tile) else l, true)
            key = null; overHide = false; zone = null
        },
    )

    private fun track() {
        val k = key ?: return
        overHide = zone?.contains(finger) == true
        if (overHide) return
        val target = tiles.entries.firstOrNull { (t, r) ->
            t != k && if (vertical) finger.y >= r.top && finger.y < r.bottom else finger.x >= r.left && finger.x < r.right
        }?.key ?: return
        val l = layout()
        if (target in l.shown) onLayout(l.move(k, target), false)
    }

    fun placed(tile: String, r: Rect) { tiles[tile] = r }
    fun gone(tile: String) { tiles.remove(tile) }

    /** Runs while a tile is lifted: near either end of the dock it scrolls on, so hidden-by-scroll places are reachable. */
    suspend fun edgeScroll(scroll: ScrollState, tilePx: Float) {
        snapshotFlow { finger }.collectLatest {
            // Frames run only while the finger rests near an end and there is something left to scroll.
            while (true) {
                val v = view ?: break
                val a = if (vertical) it.y - v.top else it.x - v.left
                val len = if (vertical) v.height else v.width
                val step = tilePx * EDGE_SPEED
                val by = if (overHide) break else if (a < tilePx * EDGE) -step else if (a > len - tilePx * EDGE) step else break
                withFrameNanos { }
                if (scroll.dispatchRawDelta(by) == 0f) break
                track()
            }
        }
    }

    /** The dock's visible tile strip in root px. */
    var view: Rect? = null

    private companion object { const val EDGE = 0.6f; const val EDGE_SPEED = 0.08f }
}

/** Records where a tile is, leaves a gap while it is lifted, and slides it to its new place when the order changes. */
@Composable
fun Modifier.liftTarget(lift: TileLift, key: String, reduced: Boolean): Modifier {
    val scope = rememberCoroutineScope()
    val slide = remember { Animatable(IntOffset.Zero, IntOffset.VectorConverter) }
    var last by remember { mutableStateOf<IntOffset?>(null) }
    DisposableEffect(key) { onDispose { lift.gone(key) } }
    return onGloballyPositioned { lift.placed(key, Rect(it.positionInRoot(), it.size.toSize())) }
        .onPlaced { at ->
            val now = at.positionInParent().round(); val old = last
            last = now
            if (old != null && old != now && !reduced && lift.key != null) scope.launch { slide.snapTo(old - now + slide.value); slide.animateTo(IntOffset.Zero, Motion.settle()) }
        }
        .offset { slide.value }
        .graphicsLayer { alpha = if (lift.key == key) 0f else 1f }
}
