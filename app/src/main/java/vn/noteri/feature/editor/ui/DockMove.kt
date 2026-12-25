package vn.noteri.feature.editor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.Motion

/** Distances (px) that decide where a dragged dock lands; see [DockMath.drop]. */
class DockFeel(val zone: Float, val stick: Float, val fling: Float, val still: Float, val reduced: Boolean)

/**
 * Moving the dock: the grip (or the long-pressed cursor) reports the finger in root px. [shrink] 0 = dock at its place,
 * 1 = capsule under the finger; letting go runs it back to 0, so the dock grows out of the finger into its new place.
 */
@Stable
class DockMove(private val scope: CoroutineScope) {
    lateinit var feel: DockFeel
    var pos = DockPos()
    var onDrop: (DockPos) -> Unit = {}
    /** Set by the placement: its origin in the root and its size. */
    var origin = Offset.Zero
    var box = IntSize.Zero

    var dragging by mutableStateOf(false); private set
    /** Finger in placement coordinates. */
    var finger by mutableStateOf(Offset.Zero); private set
    val shrink = Animatable(0f)
    /** The capsule is on screen. */
    val lifted by derivedStateOf { dragging || shrink.value > 0f }
    private var startAt = Offset.Zero
    private var far = false
    private val speed = VelocityTracker()

    /** Where letting go right now would put the dock (without a fling). */
    val landing: DockPos by derivedStateOf { target(finger, Offset.Zero) }

    fun start(root: Offset, now: Long) {
        finger = root - origin; startAt = finger; far = false
        speed.resetTracking(); speed.addPosition(now, root)
        dragging = true
        scope.launch { if (feel.reduced) shrink.snapTo(1f) else shrink.animateTo(1f, Motion.settle()) }
    }

    fun by(root: Offset, now: Long) {
        finger = root - origin; speed.addPosition(now, root)
        if ((finger - startAt).getDistance() > feel.still) far = true
    }

    fun end(cancelled: Boolean = false) {
        if (!dragging) return
        // Picked up and put down on the spot: it stays where it was.
        if (far && !cancelled && box.width > 0 && box.height > 0) {
            val v = speed.calculateVelocity()
            onDrop(target(finger, Offset(v.x, v.y)))
        }
        dragging = false
        scope.launch { if (feel.reduced) shrink.snapTo(0f) else shrink.animateTo(0f, Motion.settle()) }
    }

    private fun target(f: Offset, v: Offset) =
        if (box.width == 0 || box.height == 0) pos
        else DockMath.drop(f.x, f.y, box.width, box.height, v.x, v.y, feel.fling, feel.zone, pos.edge, feel.stick)
}
