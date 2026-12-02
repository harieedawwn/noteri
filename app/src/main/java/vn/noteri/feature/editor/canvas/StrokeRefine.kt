package vn.noteri.feature.editor.canvas

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.input.WritingFeel
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Invisible micro-refine of a finished stroke (page points): resample the input at [WritingFeel.REFINE_STEP],
 * smooth it with a small binomial kernel while corners (turns > [WritingFeel.REFINE_CORNER_DEG] over ~3pt) and
 * both ends stay put, and never move any point more than [maxShift] from where it was drawn. Shape is unchanged;
 * only jaggies go. Time, pressure, tilt and orientation are interpolated along. Pure and thread-safe.
 */
object StrokeRefine {
    fun refine(
        s: InkStroke,
        maxShift: Float = WritingFeel.REFINE_MAX_SHIFT,
        passes: Int = 1,
        step: Float = WritingFeel.REFINE_STEP,
    ): InkStroke {
        if (s.count < 4) return s
        val r = resample(s, step)
        val n = r.size / InkStroke.STRIDE
        if (n < 5) return s
        val ox = FloatArray(n) { r[it * InkStroke.STRIDE] }
        val oy = FloatArray(n) { r[it * InkStroke.STRIDE + 1] }
        val fixed = corners(ox, oy, step)
        fixed[0] = true; fixed[n - 1] = true
        var x = ox.copyOf(); var y = oy.copyOf()
        val nx = FloatArray(n); val ny = FloatArray(n)
        repeat(passes) {
            for (i in 0 until n) {
                if (fixed[i] || i < 2 || i > n - 3) { nx[i] = x[i]; ny[i] = y[i]; continue }
                nx[i] = (x[i - 2] + 4 * x[i - 1] + 6 * x[i] + 4 * x[i + 1] + x[i + 2]) / 16f
                ny[i] = (y[i - 2] + 4 * y[i - 1] + 6 * y[i] + 4 * y[i + 1] + y[i + 2]) / 16f
            }
            for (i in 0 until n) {
                var dx = nx[i] - ox[i]; var dy = ny[i] - oy[i]
                val d = sqrt(dx * dx + dy * dy)
                if (d > maxShift) { dx *= maxShift / d; dy *= maxShift / d }
                nx[i] = ox[i] + dx; ny[i] = oy[i] + dy
            }
            x = nx.copyOf(); y = ny.copyOf()
        }
        for (i in 0 until n) { r[i * InkStroke.STRIDE] = x[i]; r[i * InkStroke.STRIDE + 1] = y[i] }
        return InkStroke(s.id, s.tool, s.argb, s.size, r, s.stylus)
    }

    /** Linear resample at [step] along the polyline, carrying every other channel along. */
    fun resample(s: InkStroke, step: Float): FloatArray {
        val st = InkStroke.STRIDE
        var len = 0f
        for (i in 1 until s.count) len += dist(s, i - 1, i)
        val n = (ceil(len / step).toInt() + 1).coerceAtLeast(2)
        val out = FloatArray(n * st)
        var seg = 1; var segStart = 0f; var segLen = dist(s, 0, 1)
        for (k in 0 until n) {
            val at = if (k == n - 1) len else k * len / (n - 1)
            while (seg < s.count - 1 && at > segStart + segLen) { segStart += segLen; seg++; segLen = dist(s, seg - 1, seg) }
            val f = if (segLen <= 0f) 0f else ((at - segStart) / segLen).coerceIn(0f, 1f)
            val a = (seg - 1) * st; val b = seg * st
            for (c in 0 until st) {
                val va = s.points[a + c]; val vb = s.points[b + c]
                // Missing channels (-1) stay missing.
                out[k * st + c] = if (c >= 3 && (va == InkStroke.NONE || vb == InkStroke.NONE)) InkStroke.NONE else va + (vb - va) * f
            }
        }
        return out
    }

    private fun corners(x: FloatArray, y: FloatArray, step: Float): BooleanArray {
        val n = x.size
        val k = ceil(CORNER_SPAN / step).toInt().coerceAtLeast(1)
        val turn = FloatArray(n)
        for (i in k until n - k) {
            val a1 = atan2(y[i] - y[i - k], x[i] - x[i - k]); val a2 = atan2(y[i + k] - y[i], x[i + k] - x[i])
            var d = abs(a2 - a1); if (d > Math.PI) d = (2 * Math.PI - d).toFloat()
            turn[i] = Math.toDegrees(d.toDouble()).toFloat()
        }
        val out = BooleanArray(n)
        for (i in k until n - k) {
            if (turn[i] <= WritingFeel.REFINE_CORNER_DEG) continue
            var peak = true
            for (j in maxOf(0, i - k)..minOf(n - 1, i + k)) if (turn[j] > turn[i] || (turn[j] == turn[i] && j < i)) { peak = false; break }
            if (peak) for (j in maxOf(0, i - 1)..minOf(n - 1, i + 1)) out[j] = true
        }
        return out
    }

    private fun dist(s: InkStroke, a: Int, b: Int): Float {
        val dx = s.x(b) - s.x(a); val dy = s.y(b) - s.y(a)
        return sqrt(dx * dx + dy * dy)
    }

    /** Arc distance (pt) on each side over which a turn is measured, so pixel jitter is not taken for a corner. */
    private const val CORNER_SPAN = 3f
}
