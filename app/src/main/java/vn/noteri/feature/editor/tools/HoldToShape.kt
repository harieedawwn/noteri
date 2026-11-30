package vn.noteri.feature.editor.tools

import vn.noteri.core.model.InkStroke

/**
 * Hold-to-shape hook: when the pen rests still for [HOLD_MS] at the end of a stroke, the editor asks
 * [recognizer] for a cleaner replacement (line, circle, rectangle, arrow). P07 sets the recognizer; until then
 * strokes stay as drawn.
 */
fun interface ShapeRecognizer {
    /** Returns the replacement stroke (same id) or null to keep [stroke]. */
    fun recognize(stroke: InkStroke): InkStroke?
}

object HoldToShape {
    const val HOLD_MS = 500f
    /** Page points the pen may drift while "still". */
    const val STILL_RADIUS = 2.5f

    @Volatile var recognizer: ShapeRecognizer? = null

    /** True when the last [HOLD_MS] of [s] stayed within [STILL_RADIUS] of its final point. */
    fun heldStill(s: InkStroke): Boolean {
        val n = s.count
        if (n < 2) return false
        val endT = s.t(n - 1); val ex = s.x(n - 1); val ey = s.y(n - 1)
        if (endT - s.t(0) < HOLD_MS) return false
        val r2 = STILL_RADIUS * STILL_RADIUS
        for (i in n - 1 downTo 0) {
            val dx = s.x(i) - ex; val dy = s.y(i) - ey
            if (dx * dx + dy * dy > r2) return endT - s.t(i + 1) >= HOLD_MS
        }
        return false
    }

    fun apply(s: InkStroke): InkStroke = if (heldStill(s)) recognizer?.recognize(s) ?: s else s
}
