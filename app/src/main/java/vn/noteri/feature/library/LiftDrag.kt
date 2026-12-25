package vn.noteri.feature.library

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/** Callbacks of [liftDrag]; positions are relative to the element that has the modifier. */
interface LiftDragHandler {
    /** The finger rested long enough. True = the gesture belongs to the drag now. */
    fun lift(at: Offset): Boolean
    fun move(to: Offset)
    fun drop()
    fun cancel()
}

/**
 * Long-press, then drag, for a whole screen area. It sits above lists, pagers and buttons and watches the first pass, so once
 * the finger has rested nothing below scrolls or clicks; before that it touches nothing.
 */
@Composable
fun Modifier.liftDrag(handler: LiftDragHandler): Modifier {
    val h by rememberUpdatedState(handler)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!restsLongEnough(down.id, down.position)) return@awaitEachGesture
            val mine = h.lift(down.position)
            if (!mine) return@awaitEachGesture
            var open = true
            try {
                while (open) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id }
                    if (c == null || !c.pressed) {
                        open = false
                        // A consumed "up" is how Compose reports a gesture the system took away.
                        if (c == null || c.isConsumed) h.cancel() else h.drop()
                    } else if (c.positionChange() != Offset.Zero) h.move(c.position)
                    ev.changes.forEach { it.consume() }
                }
            } finally { if (open) h.cancel() }
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.restsLongEnough(id: androidx.compose.ui.input.pointer.PointerId, at: Offset): Boolean {
    val slop = viewConfiguration.touchSlop
    return withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val c = ev.changes.firstOrNull { it.id == id }
            if (c == null || !c.pressed || ev.changes.count { it.pressed } > 1 || (c.position - at).getDistance() > slop) break
        }
    } == null
}
