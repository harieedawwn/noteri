package vn.noteri.feature.editor.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlin.math.abs

/** A drag reported in root px with event times, so it can move things outside its own node. */
class RootDrag(val start: (Offset, Long) -> Unit, val by: (Offset, Long) -> Unit, val end: (cancelled: Boolean) -> Unit)

/**
 * All gestures of one dock tile: tap, long-press = pick it up ([lift]), and on the active pen a drag across the dock
 * ([resize], delta in px, bigger = up or right). A drag along the dock is left to its scroll.
 */
@Composable
fun Modifier.tileGestures(
    vertical: Boolean, lift: RootDrag, resize: RootDrag?, onPress: (Boolean) -> Unit, onLongPress: () -> Unit, onTap: () -> Unit,
): Modifier {
    val at = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val nowLift by rememberUpdatedState(lift); val nowResize by rememberUpdatedState(resize)
    val tap by rememberUpdatedState(onTap); val press by rememberUpdatedState(onPress); val held by rememberUpdatedState(onLongPress)
    return onPlaced { at.value = it }
        .semantics { role = Role.Button; onClick { tap(); true } }
        .pointerInput(vertical) {
            fun root(c: PointerInputChange) = at.value?.takeIf { it.isAttached }?.localToRoot(c.position) ?: c.position
            awaitEachGesture {
                val down = awaitFirstDown()
                press(true)
                var last = down
                val first = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    var moved = Offset.Zero
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (c == null || c.isConsumed) return@withTimeoutOrNull First.CANCEL
                        if (c.changedToUp()) { c.consume(); return@withTimeoutOrNull First.TAP }
                        moved += c.positionChange(); last = c
                        val across = abs(if (vertical) moved.x else moved.y); val along = abs(if (vertical) moved.y else moved.x)
                        if (across > viewConfiguration.touchSlop && across > along) { c.consume(); return@withTimeoutOrNull if (nowResize != null) First.RESIZE else First.CANCEL }
                        if (along > viewConfiguration.touchSlop) return@withTimeoutOrNull First.CANCEL
                    }
                    @Suppress("UNREACHABLE_CODE") First.CANCEL
                }
                press(false)
                when (first) {
                    First.TAP -> tap()
                    First.RESIZE -> nowResize?.let { follow(down.id, last, it, ::root) }
                    null -> { held(); follow(down.id, last, nowLift, ::root) }
                    First.CANCEL -> Unit
                }
            }
        }
}

/** The dock's handle: a tap is a tap; the dock follows as soon as the finger passes the touch slop, no long-press. */
@Composable
fun Modifier.handleDrag(drag: RootDrag, onTap: () -> Unit): Modifier {
    val at = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val now by rememberUpdatedState(drag); val tap by rememberUpdatedState(onTap)
    return onPlaced { at.value = it }.pointerInput(Unit) {
        fun root(c: PointerInputChange) = at.value?.takeIf { it.isAttached }?.localToRoot(c.position) ?: c.position
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            var moved = Offset.Zero
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (c.changedToUp()) { c.consume(); tap(); return@awaitEachGesture }
                moved += c.positionChange(); c.consume()
                if (moved.getDistance() > viewConfiguration.touchSlop) { follow(down.id, c, now, ::root); return@awaitEachGesture }
            }
        }
    }
}

private enum class First { TAP, RESIZE, CANCEL }

private suspend fun AwaitPointerEventScope.follow(id: PointerId, from: PointerInputChange, drag: RootDrag, root: (PointerInputChange) -> Offset) {
    drag.start(root(from), from.uptimeMillis)
    var done = false
    try {
        while (true) {
            val c = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
            if (c.changedToUp()) { c.consume(); done = true; break }
            if (c.isConsumed) break
            drag.by(root(c), c.uptimeMillis); c.consume()
        }
    } finally { drag.end(!done) }
}
