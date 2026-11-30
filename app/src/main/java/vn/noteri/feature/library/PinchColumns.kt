package vn.noteri.feature.library

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Pinch on the grid: spread → 2 columns, pinch in → 3 (features.md). Observes on the Initial pass without
 * consuming, so scrolling and taps keep working. [onColumns] is called at most once per gesture.
 */
@Composable
fun Modifier.pinchColumns(columns: Int, onColumns: (Int) -> Unit): Modifier {
    val current = rememberUpdatedState(columns)
    val callback = rememberUpdatedState(onColumns)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            var fired = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size >= 2 && !fired) {
                    zoom *= event.calculateZoom()
                    val target = columnsForZoom(current.value, zoom)
                    if (target != current.value) { fired = true; callback.value(target) }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

/** Pure rule behind the gesture (tested): zoom out past 0.8 → 3 columns, zoom in past 1.25 → 2 columns. */
fun columnsForZoom(current: Int, zoom: Float): Int = when {
    zoom < ZOOM_OUT && current < MAX_COLUMNS -> current + 1
    zoom > ZOOM_IN && current > MIN_COLUMNS -> current - 1
    else -> current
}

private const val ZOOM_OUT = 0.8f
private const val ZOOM_IN = 1.25f
private const val MIN_COLUMNS = 2
private const val MAX_COLUMNS = 3
