package vn.noteri.feature.editor.input

/**
 * Decides what a new pointer does (docs/spec/ink.md "Input pipeline" step 2). Pure: the view feeds it tool types,
 * times and contact sizes, so the rules are unit-tested.
 */
class PalmFilter {
    enum class Route { INK, GESTURE, IGNORE }

    var drawWithFinger = false
    var palmRejection = true

    private var stylusDown = false
    private var lastStylusAt = Long.MIN_VALUE / 2
    /** Running estimate of a fingertip's touchMajor in px; palms are much larger. */
    private var typicalMajor = 0f

    fun stylusEvent(now: Long, down: Boolean) {
        stylusDown = down
        lastStylusAt = now
    }

    fun route(isStylus: Boolean, now: Long, touchMajor: Float): Route {
        if (isStylus) { stylusEvent(now, true); return Route.INK }
        if (palmRejection) {
            if (stylusDown || now - lastStylusAt <= STYLUS_RECENT_MS) return Route.IGNORE
            if (typicalMajor > 0f && touchMajor > typicalMajor * PALM_FACTOR) return Route.IGNORE
        }
        if (touchMajor > 0f) typicalMajor = if (typicalMajor == 0f) touchMajor else typicalMajor * 0.9f + touchMajor * 0.1f
        return if (drawWithFinger) Route.INK else Route.GESTURE
    }

    /** A finger stroke that started at [fingerStart] is cancelled when a stylus shows up within 150ms. */
    fun cancelsFingerStroke(fingerStart: Long, stylusAt: Long) = stylusAt - fingerStart in 0..CANCEL_FINGER_MS

    companion object {
        const val STYLUS_RECENT_MS = 300L
        const val CANCEL_FINGER_MS = 150L
        const val PALM_FACTOR = 2f
    }
}

/**
 * Two-finger tap = undo, three-finger tap = redo: all fingers down and up within [maxMs], none moved more than
 * the touch slop. Pure state machine.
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

    fun cancel() { moved = true }

    /** Call on the final ACTION_UP. Returns 1 (single tap), 2, 3 or 0 (not a tap). */
    fun up(now: Long): Int {
        val n = maxPointers
        maxPointers = 0
        return if (!moved && now - start <= maxMs && (n in 1..3)) n else 0
    }

    private companion object { const val MAX_P = 5 }
}
