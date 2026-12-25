package vn.noteri.feature.library

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space

/** What a drop means. Ids are plain doc and folder ids. */
class DropActions(
    val onReorder: (List<String>) -> Unit,
    val onReorderFolders: (List<String>) -> Unit,
    val onMoveDoc: (String, String) -> Unit,
    val onMoveFolder: (String, String) -> Unit,
    /** Null where there is no level above. */
    val onDocUp: ((String) -> Unit)? = null,
    val onFolderUp: ((String) -> Unit)? = null,
    /** Long-press released without moving: the ⋯ menu. */
    val onDocMenu: (String) -> Unit,
    val onFolderMenu: (String) -> Unit,
)

/** The cells' resting places, for [dragReorder] and [draggedCell]. */
@Composable
internal fun rememberSlots(grid: LazyStaggeredGridState, shelf: LazyListState? = null): Slots {
    val density = LocalDensity.current
    return remember(grid, shelf, density) { Slots(grid, with(density) { Space.screen.toPx() }, shelf) }
}

/** The grid-level gesture for docs and folders, with auto-scroll of the grid and of the folder [shelf] at their edges. */
@Composable
internal fun Modifier.dragReorder(
    drag: DragState, grid: LazyStaggeredGridState, slots: Slots, docIds: List<String>, folderIds: List<String>, drop: DropActions, shelf: LazyListState? = null,
): Modifier {
    val docs by rememberUpdatedState(docIds)
    val folders by rememberUpdatedState(folderIds)
    val act by rememberUpdatedState(drop)
    val places by rememberUpdatedState(slots)
    val reduced by rememberUpdatedState(NoteriTheme.reducedMotion)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    // Narrow: on a phone two pockets fill the shelf, and their sides must stay usable for reordering.
    val shelfEdge = with(LocalDensity.current) { Space.xxl.toPx() }
    LaunchedEffect(drag.pending, docIds) {
        val p = drag.pending ?: return@LaunchedEffect
        if (p != docIds) delay(PENDING_MAX_MS)
        drag.settle()
    }
    LaunchedEffect(drag.pendingFolders, folderIds) {
        val p = drag.pendingFolders ?: return@LaunchedEffect
        if (p != folderIds) delay(PENDING_MAX_MS)
        drag.settleFolders()
    }
    LaunchedEffect(drag.heldKey) {
        while (drag.heldKey != null) {
            if (drag.wasMoved && scrollAtEdges(drag, grid, places, shelf, shelfEdge)) drag.move(drag.pointer, places)
            delay(FRAME_MS)
        }
    }
    val handler = remember(drag) {
        object : LiftDragHandler {
            override fun lift(at: Offset): Boolean {
                val key = places.hit(at) { it in docs || it.startsWith(FOLDER_KEY) && it.removePrefix(FOLDER_KEY) in folders } ?: return false
                drag.start(key, docs, folders, at, places.rect(key)!!.topLeft)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                return true
            }
            override fun move(to: Offset) = drag.move(to, places)
            override fun cancel() {
                val key = drag.heldKey ?: return
                val from = drag.heldAt()
                drag.finish()
                scope.launch { drag.land(key, from, null, reduced) }
            }
            override fun drop() {
                val key = drag.heldKey ?: return
                val from = drag.heldAt()
                val r = drag.finish()
                val into = r.into?.let { places.rect(FOLDER_KEY + it) }
                if (r.into != null) {
                    // The cell first shrinks into the pocket; `finally` still moves it when the screen closes meanwhile.
                    scope.launch { try { drag.land(key, from, into, reduced) } finally { if (r.doc != null) act.onMoveDoc(r.doc, r.into) else act.onMoveFolder(r.folder!!, r.into) } }
                    return
                }
                apply(r, drag, docs, folders, act)
                if (r.moved) scope.launch { drag.land(key, from, null, reduced) }
            }
        }
    }
    return liftDrag(handler)
}

private fun apply(r: DragState.Result, drag: DragState, docs: List<String>, folders: List<String>, act: DropActions) {
    if (r.doc != null) when {
        !r.moved -> act.onDocMenu(r.doc)
        r.up && act.onDocUp != null -> act.onDocUp.invoke(r.doc)
        r.docs != null && r.docs != docs -> { drag.hold(r.docs); act.onReorder(r.docs) }
    } else if (r.folder != null) when {
        !r.moved -> act.onFolderMenu(r.folder)
        r.up && act.onFolderUp != null -> act.onFolderUp.invoke(r.folder)
        r.folders != null && r.folders != folders -> { drag.holdFolders(r.folders); act.onReorderFolders(r.folders) }
    }
}

/** True when something scrolled under the finger. */
private suspend fun scrollAtEdges(drag: DragState, grid: LazyStaggeredGridState, slots: Slots, shelf: LazyListState?, shelfEdge: Float): Boolean {
    val p = drag.pointer
    val row = slots.shelfRect()
    if (shelf != null && row != null && row.contains(p)) {
        if (p.x < shelfEdge && shelf.canScrollBackward) { shelf.scrollBy(-SHELF_STEP); return true }
        if (p.x > row.right - shelfEdge && shelf.canScrollForward) { shelf.scrollBy(SHELF_STEP); return true }
    }
    // A folder from the shelf can only land on the shelf, so the page stays put.
    if (shelf != null && drag.dragFolder != null) return false
    if (p.y < EDGE && grid.canScrollBackward) { grid.scrollBy(-SCROLL_STEP); return true }
    if (p.y > grid.layoutInfo.viewportSize.height - EDGE && grid.canScrollForward) { grid.scrollBy(SCROLL_STEP); return true }
    return false
}

/**
 * Lifts the held cell under the finger and, once released, springs it into its slot. [onShelf] keeps a shelf pocket near its
 * row, because the shelf clips what leaves it.
 */
@Composable
internal fun Modifier.draggedCell(drag: DragState, slots: Slots, key: String, onShelf: Boolean = false): Modifier {
    val reach = with(LocalDensity.current) { Space.m.toPx() }
    return zIndex(if (drag.heldKey == key || drag.landing?.key == key) 1f else 0f).graphicsLayer {
        val landing = drag.landing?.takeIf { it.key == key }
        if (drag.heldKey != key && landing == null) return@graphicsLayer
        val slot = slots.rect(key) ?: return@graphicsLayer
        val from = landing?.from ?: drag.heldAt()
        val t = if (landing == null) 0f else drag.landed.value
        val into = landing?.into
        val toX = if (into != null) into.center.x - size.width / 2 else slot.left
        val toY = if (into != null) into.center.y - size.height / 2 else slot.top
        translationX = lerp(from.x, toX, t) - slot.left
        translationY = (lerp(from.y, toY, t) - slot.top).let { if (onShelf) it.coerceIn(-reach, reach) else it }
        // Over a pocket the cell gets smaller: it is about to go in.
        val held = if (drag.overFolder != null || into != null) OVER_POCKET else LIFT
        val scale = lerp(held, if (into != null) SWALLOWED else 1f, t)
        scaleX = scale; scaleY = scale
        if (into != null) alpha = 1f - t
    }
}

/** Scales a pocket up while something hovers over it. */
fun Modifier.dropTarget(drag: DragState, folderId: String): Modifier =
    graphicsLayer { if (drag.overFolder == folderId) { scaleX = HOVER; scaleY = HOVER } }

private const val EDGE = 160f
private const val SCROLL_STEP = 24f
private const val SHELF_STEP = 14f
private const val FRAME_MS = 16L
private const val PENDING_MAX_MS = 1_500L
private const val LIFT = 1.04f
private const val OVER_POCKET = 0.7f
private const val SWALLOWED = 0.2f
private const val HOVER = 1.06f
