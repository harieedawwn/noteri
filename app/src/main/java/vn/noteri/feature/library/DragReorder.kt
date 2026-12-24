package vn.noteri.feature.library

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.delay
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.zIndex
import vn.noteri.core.model.Doc

/**
 * Long-press + drag in the library grid: reorder docs (neighbours slide aside) or drop onto a folder pocket to move.
 * A long-press released without moving opens the ⋯ menu instead. All per-frame state is plain fields read in
 * graphicsLayer lambdas, so dragging does not recompose the grid.
 */
@Stable
class DragState {
    var dragId by mutableStateOf<String?>(null)
        private set
    var overFolder by mutableStateOf<String?>(null)
        private set
    /** True while the pointer is in the top-edge zone and the current folder has somewhere to go up to. */
    var overUp by mutableStateOf(false)
        private set
    /** Set by the folder screen: dragging to the top edge moves the doc one level up. */
    var upEnabled = false
    /** Docs in display order while a drag is live; null otherwise. */
    var live by mutableStateOf<List<String>?>(null)
        private set
    /** The order just dropped, shown until the database reports it, so the cells do not jump back and forth. */
    var pending by mutableStateOf<List<String>?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    private var grab = Offset.Zero
    private var moved = false
    private var startAt = Offset.Zero
    private var origin = Offset.Zero
    private val pockets = HashMap<String, Rect>()

    fun order(docs: List<Doc>): List<Doc> {
        val l = live ?: pending ?: return docs
        val byId = docs.associateBy { it.id }
        val out = l.mapNotNull { byId[it] }
        return if (out.size == docs.size) out else docs
    }

    fun registerPocket(id: String, bounds: Rect) { pockets[id] = bounds }
    fun unregisterPocket(id: String) { pockets.remove(id) }
    fun setOrigin(o: Offset) { origin = o }

    internal fun start(id: String, ids: List<String>, at: Offset, itemTopLeft: Offset) {
        pending = null; dragId = id; live = ids; pointer = at; grab = at - itemTopLeft; moved = false; startAt = at; overFolder = null
    }

    internal fun move(at: Offset, state: LazyStaggeredGridState) {
        pointer = at
        if (!moved && (at - startAt).getDistance() > SLOP) moved = true
        val window = at + origin
        overFolder = pockets.entries.firstOrNull { it.value.contains(window) }?.key
        overUp = upEnabled && moved && at.y < UP_ZONE
        if (overUp) return
        if (overFolder != null) return
        val id = dragId ?: return
        val hit = state.layoutInfo.visibleItemsInfo.firstOrNull { i ->
            val k = i.key as? String
            k != null && k != id && !k.startsWith("f-") && at.x >= i.offset.x && at.x < i.offset.x + i.size.width &&
                at.y >= i.offset.y && at.y < i.offset.y + i.size.height
        } ?: return
        val l = live ?: return
        val from = l.indexOf(id)
        val to = l.indexOf(hit.key as String)
        if (from < 0 || to < 0 || from == to) return
        live = l.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Top-left of the grabbed item given the pointer: used to translate the dragged cell. */
    fun translationFor(currentTopLeft: Offset): Offset = pointer - grab - currentTopLeft

    internal val wasMoved get() = moved

    internal fun hold(ids: List<String>) { pending = ids }
    internal fun settle() { pending = null }
    internal fun finish(): Result {
        val r = Result(dragId, overFolder, live, moved, overUp)
        dragId = null; overFolder = null; live = null; overUp = false
        return r
    }

    class Result(val id: String?, val folderId: String?, val order: List<String>?, val moved: Boolean, val up: Boolean = false)
}

/** Grid-level gesture. [onTap] = long-press without drag (menu). */
@Composable
fun Modifier.dragReorder(
    drag: DragState,
    grid: LazyStaggeredGridState,
    docIds: List<String>,
    onReorder: (List<String>) -> Unit,
    onMoveToFolder: (String, String) -> Unit,
    onMoveUp: ((String) -> Unit)? = null,
    onLongPressOnly: (String) -> Unit,
): Modifier {
    val ids = rememberUpdatedState(docIds)
    // pointerInput(grid) below lives as long as the grid, so it must read the newest callbacks (new docs, new state).
    val reorder = rememberUpdatedState(onReorder)
    val moveToFolder = rememberUpdatedState(onMoveToFolder)
    val longPress = rememberUpdatedState(onLongPressOnly)
    val moveUp = rememberUpdatedState(onMoveUp)
    LaunchedEffect(drag.pending, docIds) {
        val p = drag.pending ?: return@LaunchedEffect
        if (p != docIds) delay(PENDING_MAX_MS)
        drag.settle()
    }
    LaunchedEffect(drag.dragId) {
        // Edge auto-scroll while a doc is held near the top or bottom of the grid.
        while (drag.dragId != null) {
            val h = grid.layoutInfo.viewportSize.height
            val y = drag.pointer.y
            when {
                y < EDGE -> grid.scrollBy(-SCROLL_STEP)
                y > h - EDGE -> grid.scrollBy(SCROLL_STEP)
            }
            delay(FRAME_MS)
        }
    }
    return this.onGloballyPositioned { drag.setOrigin(it.positionInWindow()) }.pointerInput(grid) {
        detectDragGesturesAfterLongPress(
            onDragStart = { at ->
                val hit = grid.layoutInfo.visibleItemsInfo.firstOrNull { i ->
                    val k = i.key as? String
                    k != null && k in ids.value && at.x >= i.offset.x && at.x < i.offset.x + i.size.width &&
                        at.y >= i.offset.y && at.y < i.offset.y + i.size.height
                }
                if (hit != null) drag.start(hit.key as String, ids.value, at, Offset(hit.offset.x.toFloat(), hit.offset.y.toFloat()))
            },
            onDrag = { change, delta ->
                if (drag.dragId != null) {
                    change.consume()
                    drag.move(change.position, grid)
                }
            },
            onDragEnd = { finishDrag(drag, ids.value, reorder.value, moveToFolder.value, longPress.value, moveUp.value) },
            onDragCancel = { drag.finish() },
        )
    }
}

private fun finishDrag(
    drag: DragState, ids: List<String>, onReorder: (List<String>) -> Unit,
    onMove: (String, String) -> Unit, onPress: (String) -> Unit, onUp: ((String) -> Unit)? = null,
) {
    val r = drag.finish()
    val id = r.id ?: return
    when {
        r.up && onUp != null -> onUp(id)
        r.folderId != null -> onMove(id, r.folderId)
        !r.moved -> onPress(id)
        r.order != null && r.order != ids -> { drag.hold(r.order); onReorder(r.order) }
    }
}

/** Lifts the dragged cell under the finger; other cells animate normally. */
@Composable
fun Modifier.draggedCell(drag: DragState, grid: LazyStaggeredGridState, id: String): Modifier =
    this.zIndex(if (drag.dragId == id) 1f else 0f).graphicsLayer {
        if (drag.dragId == id) {
            val info = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
            if (info != null) {
                val t = drag.translationFor(Offset(info.offset.x.toFloat(), info.offset.y.toFloat()))
                translationX = t.x; translationY = t.y
            }
            scaleX = LIFT; scaleY = LIFT; shadowElevation = 0f
        }
    }

/** Marks a pocket as a drop target and scales it up while a doc hovers over it. */
@Composable
fun Modifier.dropTarget(drag: DragState, folderId: String): Modifier {
    // A pocket scrolled out of the grid leaves composition: forget its rectangle or it stays an invisible drop target.
    DisposableEffect(drag, folderId) { onDispose { drag.unregisterPocket(folderId) } }
    return this.onGloballyPositioned { drag.registerPocket(folderId, it.boundsInWindow()) }
        .graphicsLayer { if (drag.overFolder == folderId) { scaleX = HOVER; scaleY = HOVER } }
}

private const val SLOP = 24f
private const val UP_ZONE = 56f
private const val EDGE = 160f
private const val SCROLL_STEP = 24f
private const val FRAME_MS = 16L
private const val PENDING_MAX_MS = 1_500L
private const val LIFT = 1.04f
private const val HOVER = 1.06f
