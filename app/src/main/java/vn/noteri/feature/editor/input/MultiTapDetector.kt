package vn.noteri.feature.editor.input

/**
 * Finger taps on the canvas: all fingers down and up within [maxMs], none moved more than the touch slop, and no
 * stylus among them. Pure state machine; [GestureEngine] turns the result into actions. Fingers are keyed by their
 * pointer ID (stable while they stay down), never by index: when finger 0 lifts first, finger 1 becomes index 0.
 */
class MultiTapDetector(private val slop: Float, private val maxMs: Long = 250L) {
    private var start = 0L
    private var maxPointers = 0
    private var moved = false
    private val downX = FloatArray(MAX_ID)
    private val downY = FloatArray(MAX_ID)

    fun down(now: Long, pointerId: Int, x: Float, y: Float, pointers: Int) {
        if (pointers == 1) { start = now; maxPointers = 1; moved = false }
        maxPointers = maxOf(maxPointers, pointers)
        if (pointerId in 0 until MAX_ID) { downX[pointerId] = x; downY[pointerId] = y }
    }

    fun move(pointerId: Int, x: Float, y: Float) {
        if (pointerId !in 0 until MAX_ID) return
        val dx = x - downX[pointerId]; val dy = y - downY[pointerId]
        if (dx * dx + dy * dy > slop * slop) moved = true
    }

    /** A stylus touched during this stream: it never counts as a gesture. */
    fun cancel() { moved = true }

    /** Call on the final ACTION_UP. Returns the finger count (1–4) of a tap, or 0 when it was not a tap. */
    fun up(now: Long): Int {
        val n = maxPointers
        maxPointers = 0
        return if (!moved && now - start <= maxMs && (n in 1..MAX_FINGERS)) n else 0
    }

    companion object {
        private const val MAX_ID = 32
        const val MAX_FINGERS = 4
    }
}
