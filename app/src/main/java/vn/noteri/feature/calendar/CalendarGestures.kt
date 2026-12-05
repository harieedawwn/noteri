package vn.noteri.feature.calendar

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot

/** Pinch ratio beyond which a pinch switches view. */
private const val PINCH_IN = 0.8f
private const val PINCH_OUT = 1.25f

/** Fraction of the width a swipe must cover (or a fling speed) to change period. */
private const val SWIPE_FRACTION = 0.18f
private const val EARLY_CLAIM = 0.7f
private const val H_BIAS = 1.2f

/**
 * One-finger horizontal swipe (→ [onSwipe] with +1 next / -1 previous) and two-finger pinch (→ [onPinch] with zoomIn and the
 * pinch centre as fractions of the area). Vertical scrolling inside is left alone: a swipe is only taken when the drag is
 * mostly horizontal and nobody consumed it.
 */
@Composable
fun Modifier.calendarGestures(onSwipe: (Int) -> Unit, onPinch: (Boolean, Float, Float) -> Unit): Modifier {
    val swipe = rememberUpdatedState(onSwipe)
    val pinch = rememberUpdatedState(onPinch)
    val slop = LocalViewConfiguration.current.touchSlop
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var dx = 0f
            var dy = 0f
            var swiping = false
            var startDist = 0f
            var center = Offset.Zero
            var ratio = 1f
            var pinched = false
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Main)
                val down = ev.changes.filter { it.pressed }
                if (down.size >= 2) {
                    val a = down[0].position
                    val b = down[1].position
                    val d = hypot(a.x - b.x, a.y - b.y)
                    if (startDist == 0f) startDist = d
                    center = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                    ratio = if (startDist > 0f) d / startDist else 1f
                    pinched = true
                    swiping = false
                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                } else if (down.size == 1 && !pinched) {
                    val c = down[0]
                    val delta = c.position - c.previousPosition
                    if (!c.isConsumed) { dx += delta.x; dy += delta.y }
                    // Claim the drag slightly before the tab pager above does (its slop is the full touchSlop), so the two never fight.
                    if (!swiping && abs(dx) > slop * EARLY_CLAIM && abs(dx) > abs(dy) * H_BIAS && !c.isConsumed) swiping = true
                    if (swiping && c.positionChanged()) c.consume()
                }
                if (ev.changes.all { it.changedToUp() || !it.pressed }) break
            }
            if (pinched) {
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                when {
                    ratio > PINCH_OUT -> pinch.value(true, (center.x / w).coerceIn(0f, 1f), (center.y / h).coerceIn(0f, 1f))
                    ratio < PINCH_IN -> pinch.value(false, (center.x / w).coerceIn(0f, 1f), (center.y / h).coerceIn(0f, 1f))
                }
            } else if (swiping && abs(dx) > size.width * SWIPE_FRACTION) swipe.value(if (dx < 0) 1 else -1)
        }
    }
}
