package vn.noteri.core.model

import androidx.compose.runtime.Immutable
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Tilt part of [PenOffset] (docs/spec/v5/pen-offset.md): shift = `ka·d + kb·d⊥` with `d = lean − h0`, all in screen px.
 * [h0x]/[h0y] is the lean of the usual grip, where the shift is zero. [pxPerMm] makes the clamps physical.
 * [on] = the "Bù theo độ nghiêng" switch; the coefficients survive switching it off.
 */
@Immutable
data class TiltTerm(val ka: Float, val kb: Float, val h0x: Float, val h0y: Float, val pxPerMm: Float, val on: Boolean = true) {
    fun dx(hx: Float, hy: Float) = ka * (hx - h0x) - kb * (hy - h0y)
    fun dy(hx: Float, hy: Float) = ka * (hy - h0y) + kb * (hx - h0x)
}

/** Lean vector of a pen: `min(tan tilt, 1.7) · (sin φ, −cos φ)`, from AXIS_TILT and AXIS_ORIENTATION (rad). */
object Lean {
    const val MAX = 1.7f
    private const val FLAT = 1.55f

    private fun length(tilt: Float) = tan(tilt.coerceIn(0f, FLAT)).coerceAtMost(MAX)
    fun x(tilt: Float, orientation: Float) = length(tilt) * sin(orientation)
    fun y(tilt: Float, orientation: Float) = -length(tilt) * cos(orientation)
}

/** One calibration tap with the pen's lean at that moment. */
data class LeanSample(val tap: OffsetSample, val hx: Float, val hy: Float)

object TiltFit {
    private const val MAX_MM = 3f
    private const val MIN_SPREAD_DEG = 8.0
    private const val RIDGE = 0.05

    /**
     * Fits ka, kb on what [base] (the v1 affine fit) leaves over. Null = no usable tilt information (spread under 8°, or
     * leaving one tap out predicts no better than v1), and the offset then behaves exactly like v1.
     */
    fun fit(base: PenOffset, samples: List<LeanSample>, h0x: Float, h0y: Float, pxPerMm: Float): TiltTerm? {
        if (samples.size < 3 || spreadDeg(samples) < MIN_SPREAD_DEG) return null
        val n = samples.size
        val dx = DoubleArray(n); val dy = DoubleArray(n); val rx = DoubleArray(n); val ry = DoubleArray(n)
        // d and d⊥ are orthogonal with equal length, so the two coefficients solve separately.
        var s = 0.0; var a = 0.0; var b = 0.0
        for ((i, p) in samples.withIndex()) {
            dx[i] = (p.hx - h0x).toDouble(); dy[i] = (p.hy - h0y).toDouble()
            rx[i] = (p.tap.x - base.mapX(p.tap.rawX, p.tap.rawY)).toDouble()
            ry[i] = (p.tap.y - base.mapY(p.tap.rawX, p.tap.rawY)).toDouble()
            s += dx[i] * dx[i] + dy[i] * dy[i]
            a += dx[i] * rx[i] + dy[i] * ry[i]
            b += dx[i] * ry[i] - dy[i] * rx[i]
        }
        var without = 0.0; var with = 0.0
        for (i in 0 until n) {
            val d = s - dx[i] * dx[i] - dy[i] * dy[i] + RIDGE
            val ka = (a - dx[i] * rx[i] - dy[i] * ry[i]) / d
            val kb = (b - dx[i] * ry[i] + dy[i] * rx[i]) / d
            val ex = rx[i] - ka * dx[i] + kb * dy[i]; val ey = ry[i] - ka * dy[i] - kb * dx[i]
            with += ex * ex + ey * ey; without += rx[i] * rx[i] + ry[i] * ry[i]
        }
        if (with >= without) return null
        val max = (MAX_MM * pxPerMm).toDouble()
        return TiltTerm((a / (s + RIDGE)).coerceIn(-max, max).toFloat(), (b / (s + RIDGE)).coerceIn(-max, max).toFloat(), h0x, h0y, pxPerMm)
    }

    /** Largest angle between the pen's directions in any two taps. */
    fun spreadDeg(samples: List<LeanSample>): Double {
        var most = 0.0
        for (i in samples.indices) for (j in 0 until i) {
            val p = samples[i]; val q = samples[j]
            val dot = 1.0 + p.hx * q.hx + p.hy * q.hy
            val len = sqrt(1.0 + p.hx * p.hx + p.hy * p.hy) * sqrt(1.0 + q.hx * q.hx + q.hy * q.hy)
            most = maxOf(most, Math.toDegrees(acos((dot / len).coerceIn(-1.0, 1.0))))
        }
        return most
    }
}

/**
 * The tilt shift along one stroke. The lean is low-passed ([TAU_MS]) from the DOWN sample's own value and the shift moves
 * at most [MAX_STEP_MM] per event, so the correction never jumps inside a stroke. Positions are never filtered.
 */
class TiltFollower {
    var dx = 0f; private set
    var dy = 0f; private set
    private var hx = 0f; private var hy = 0f; private var at = 0L

    fun begin(k: TiltTerm, leanX: Float, leanY: Float, now: Long) {
        hx = leanX; hy = leanY; at = now
        dx = k.dx(hx, hy); dy = k.dy(hx, hy)
    }

    fun step(k: TiltTerm, leanX: Float, leanY: Float, now: Long) {
        val a = 1f - exp(-(now - at).coerceAtLeast(0L) / TAU_MS)
        at = now
        hx += a * (leanX - hx); hy += a * (leanY - hy)
        val mx = k.dx(hx, hy) - dx; val my = k.dy(hx, hy) - dy
        val len = hypot(mx, my); val max = MAX_STEP_MM * k.pxPerMm
        val f = if (len > max) max / len else 1f
        dx += mx * f; dy += my * f
    }

    companion object {
        const val TAU_MS = 120f
        const val MAX_STEP_MM = 0.09f
    }
}
