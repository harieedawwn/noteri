package vn.noteri.core.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pen offset correction in screen px: `x' = a·x + b·y + c`, `y' = d·x + e·y + f` (docs/spec/ink.md).
 * Applied to a copy of every MotionEvent before it reaches Ink, so wet and dry ink land where the user aimed.
 */
@Immutable
data class PenOffset(
    val a: Float = 1f, val b: Float = 0f, val c: Float = 0f,
    val d: Float = 0f, val e: Float = 1f, val f: Float = 0f,
    val enabled: Boolean = false,
    /** Follows the grip on pens that report tilt; null = the plain affine map (v1). */
    val tilt: TiltTerm? = null,
) {
    /** The tilt part in effect; null when there is none or its switch is off. */
    val activeTilt get() = tilt?.takeIf { enabled && it.on }
    val isIdentity get() = !enabled || (tilt == null && a == 1f && b == 0f && c == 0f && d == 0f && e == 1f && f == 0f)

    fun mapX(x: Float, y: Float) = if (enabled) a * x + b * y + c else x
    fun mapY(x: Float, y: Float) = if (enabled) d * x + e * y + f else y

    /** Fine-tune: shifts the result by (dx, dy) px. */
    fun nudged(dx: Float, dy: Float) = copy(c = c + dx, f = f + dy, enabled = true)

    /** Shift at a point, for the "Ngang / Dọc" readout. */
    fun shiftX(x: Float, y: Float) = mapX(x, y) - x
    fun shiftY(x: Float, y: Float) = mapY(x, y) - y

    fun toFloats() = floatArrayOf(a, b, c, d, e, f)

    companion object {
        val Identity = PenOffset()

        fun fromFloats(v: FloatArray?, enabled: Boolean): PenOffset =
            if (v == null || v.size != 6) Identity.copy(enabled = enabled)
            else PenOffset(v[0], v[1], v[2], v[3], v[4], v[5], enabled)
    }
}

/** One calibration tap: where the pen hit ([rawX], [rawY]) versus the target centre ([x], [y]), screen px. */
data class OffsetSample(val rawX: Float, val rawY: Float, val x: Float, val y: Float)

object PenOffsetFit {
    /** Linear part may scale/shear at most this much; beyond it the fit is noise, so we fall back. */
    private const val MAX_LINEAR_DEVIATION = 0.15f
    private const val MIN_NORMALIZED_DET = 1e-3

    /** Least-squares affine fit; translation (mean shift) with < 3 samples or an ill-conditioned set. */
    fun fit(samples: List<OffsetSample>): PenOffset {
        if (samples.isEmpty()) return PenOffset.Identity.copy(enabled = true)
        if (samples.size < 3) return translation(samples)
        // Normalise inputs so the conditioning check does not depend on screen size.
        val mx = samples.map { it.rawX }.average(); val my = samples.map { it.rawY }.average()
        val s = sqrt(samples.sumOf { (it.rawX - mx).let { d -> d * d } + (it.rawY - my).let { d -> d * d } } / samples.size)
        if (s < 1e-6) return translation(samples)
        var sxx = 0.0; var sxy = 0.0; var syy = 0.0; var sx = 0.0; var sy = 0.0
        var bx0 = 0.0; var bx1 = 0.0; var bx2 = 0.0; var by0 = 0.0; var by1 = 0.0; var by2 = 0.0
        for (p in samples) {
            val u = (p.rawX - mx) / s; val v = (p.rawY - my) / s
            sxx += u * u; sxy += u * v; syy += v * v; sx += u; sy += v
            bx0 += u * p.x; bx1 += v * p.x; bx2 += p.x
            by0 += u * p.y; by1 += v * p.y; by2 += p.y
        }
        val n = samples.size.toDouble()
        val m = arrayOf(doubleArrayOf(sxx, sxy, sx), doubleArrayOf(sxy, syy, sy), doubleArrayOf(sx, sy, n))
        val det = det3(m)
        if (abs(det) / (n * n * n) < MIN_NORMALIZED_DET) return translation(samples)
        val px = solve3(m, det, doubleArrayOf(bx0, bx1, bx2))
        val py = solve3(m, det, doubleArrayOf(by0, by1, by2))
        // Undo normalisation: x' = pu·(x−mx)/s + pv·(y−my)/s + pc.
        val a = px[0] / s; val b = px[1] / s; val c = px[2] - a * mx - b * my
        val d = py[0] / s; val e = py[1] / s; val f = py[2] - d * mx - e * my
        val sane = abs(a - 1) <= MAX_LINEAR_DEVIATION && abs(e - 1) <= MAX_LINEAR_DEVIATION &&
            abs(b) <= MAX_LINEAR_DEVIATION && abs(d) <= MAX_LINEAR_DEVIATION
        if (!sane) return translation(samples)
        return PenOffset(a.toFloat(), b.toFloat(), c.toFloat(), d.toFloat(), e.toFloat(), f.toFloat(), enabled = true)
    }

    fun translation(samples: List<OffsetSample>): PenOffset {
        if (samples.isEmpty()) return PenOffset.Identity.copy(enabled = true)
        val dx = samples.map { it.x - it.rawX }.average().toFloat()
        val dy = samples.map { it.y - it.rawY }.average().toFloat()
        return PenOffset(c = dx, f = dy, enabled = true)
    }

    private fun det3(m: Array<DoubleArray>) =
        m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) -
            m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0]) +
            m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0])

    // Cramer's rule: tiny fixed-size system, no allocation-heavy solver needed.
    private fun solve3(m: Array<DoubleArray>, det: Double, r: DoubleArray) = DoubleArray(3) { col ->
        val c = Array(3) { i -> DoubleArray(3) { j -> if (j == col) r[i] else m[i][j] } }
        det3(c) / det
    }
}
