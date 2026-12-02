package vn.noteri.feature.editor.input

import kotlin.math.PI
import kotlin.math.sqrt

/**
 * One Euro filter on 2D positions (Casiez et al. 2012): a low-pass whose cutoff rises with speed, so slow
 * movement loses its tremor and fast movement keeps up. Allocation-free; [copyFrom] lets prediction peek ahead
 * without disturbing the real state.
 */
class OneEuroFilter(var fcMin: Float = WritingFeel.FC_MIN_CRISP, var beta: Float = WritingFeel.BETA_CRISP, var dCutoff: Float = WritingFeel.D_CUTOFF) {
    var x = 0f; private set
    var y = 0f; private set
    private var dx = 0f
    private var dy = 0f
    private var lastMs = 0L
    private var started = false

    fun reset() { started = false; dx = 0f; dy = 0f }

    fun copyFrom(o: OneEuroFilter) {
        fcMin = o.fcMin; beta = o.beta; dCutoff = o.dCutoff
        x = o.x; y = o.y; dx = o.dx; dy = o.dy; lastMs = o.lastMs; started = o.started
    }

    /** Feeds one sample; the result is in [x], [y]. */
    fun filter(rx: Float, ry: Float, ms: Long) {
        if (!started) { x = rx; y = ry; lastMs = ms; started = true; return }
        val dt = ((ms - lastMs).coerceAtLeast(1L)) / 1000f
        lastMs = ms
        val ad = alpha(dCutoff, dt)
        dx += ad * ((rx - x) / dt - dx)
        dy += ad * ((ry - y) / dt - dy)
        val speed = sqrt(dx * dx + dy * dy)
        val a = alpha(fcMin + beta * speed, dt)
        x += a * (rx - x)
        y += a * (ry - y)
    }

    private fun alpha(cutoff: Float, dt: Float): Float {
        val tau = 1f / (2f * PI.toFloat() * cutoff)
        return 1f / (1f + tau / dt)
    }
}
