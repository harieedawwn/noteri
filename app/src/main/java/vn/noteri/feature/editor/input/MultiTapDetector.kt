package vn.noteri.feature.editor.input

/**
 * Finger taps on the canvas: all fingers down and up within [maxMs], none moved more than the touch slop, and no
 * stylus among them. Pure state machine; [GestureEngine] turns the result into actions.
 */
class MultiTapDetector(private val slop: Float, private val maxMs: Long = 250L) {
    private var start = 0L
    private var maxPointers = 0
    private var moved = false
    private val downX = FloatArray(MAX_P)
    private val downY = FloatArray(MAX_P)

    fun down(now: Long, index: Int, x: Float, y: Float, pointers: Int) {
        if (pointers == 1) { start = now; maxPointers = 1; moved = false }
        maxPointers = maxOf(maxPointers, pointers)
        if (index < MAX_P) { downX[index] = x; downY[index] = y }
    }

    fun move(index: Int, x: Float, y: Float) {
        if (index >= MAX_P) return
        val dx = x - downX[index]; val dy = y - downY[index]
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
        private const val MAX_P = 6
        const val MAX_FINGERS = 4
    }
}
