package vn.noteri.feature.calendar

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.hypot

/** Pinch ratio beyond which a pinch switches view. */
private const val PINCH_IN = 0.8f
private const val PINCH_OUT = 1.25f

/**
 * Two-finger pinch: [onPinch] gets zoomIn and the pinch centre as fractions of the area. Watches the first pass, so the pager
 * and the hour scroll below never see the second finger. [enabled] is false while an item is held.
 */
@Composable
fun Modifier.pinchView(enabled: () -> Boolean, onPinch: (Boolean, Float, Float) -> Unit): Modifier {
    val pinch = rememberUpdatedState(onPinch)
    val on = rememberUpdatedState(enabled)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var startDist = 0f
            var center = Offset.Zero
            var ratio = 1f
            do {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                var a = Offset.Unspecified
                var b = Offset.Unspecified
                for (c in ev.changes) if (c.pressed) { if (a == Offset.Unspecified) a = c.position else if (b == Offset.Unspecified) b = c.position }
                if (b != Offset.Unspecified && on.value()) {
                    val d = hypot(a.x - b.x, a.y - b.y)
                    if (startDist == 0f) startDist = d
                    center = (a + b) / 2f
                    ratio = if (startDist > 0f) d / startDist else 1f
                }
                if (startDist > 0f) ev.changes.forEach { it.consume() }
            } while (ev.changes.any { it.pressed })
            if (startDist == 0f) return@awaitEachGesture
            val fx = (center.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            val fy = (center.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
            if (ratio > PINCH_OUT) pinch.value(true, fx, fy) else if (ratio < PINCH_IN) pinch.value(false, fx, fy)
        }
    }
}
