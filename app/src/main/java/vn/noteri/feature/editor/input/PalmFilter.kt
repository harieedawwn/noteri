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
    /** True while a stylus touches the screen: any finger that lands now is a resting hand. */
    val stylusIsDown get() = stylusDown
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
