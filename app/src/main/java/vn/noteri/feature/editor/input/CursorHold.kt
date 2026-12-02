package vn.noteri.feature.editor.input

import kotlin.math.hypot

/**
 * Cursor mode, one finger on empty paper: moving right away pans; holding still for [holdMs] and then moving (or just
 * lifting) means lasso. Pure timing logic; the router posts the timeout.
 */
class CursorHold(private val slop: Float, val holdMs: Long = 350L) {
    enum class Decision { UNDECIDED, PAN, LASSO }

    var decision = Decision.UNDECIDED; private set
    private var downAt = 0L
    private var downX = 0f
    private var downY = 0f

    fun down(now: Long, x: Float, y: Float) { decision = Decision.UNDECIDED; downAt = now; downX = x; downY = y }

    fun move(now: Long, x: Float, y: Float): Decision {
        if (decision != Decision.UNDECIDED) return decision
        if (hypot(x - downX, y - downY) > slop) decision = if (now - downAt >= holdMs) Decision.LASSO else Decision.PAN
        return decision
    }

    /** The hold timer fired without the finger leaving the slop circle. */
    fun timeout(now: Long): Decision {
        if (decision == Decision.UNDECIDED && now - downAt >= holdMs) decision = Decision.LASSO
        return decision
    }
}
