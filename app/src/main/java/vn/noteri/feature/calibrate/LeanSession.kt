package vn.noteri.feature.calibrate

import androidx.annotation.StringRes
import vn.noteri.R
import vn.noteri.core.model.LeanSample
import vn.noteri.core.model.PenOffset
import vn.noteri.core.model.TiltFit
import vn.noteri.core.model.TiltTerm
import kotlin.math.hypot

/**
 * A way to hold the pen for the tilt step. ([bx],[by]) = where the pen's body leans on screen; AXIS_ORIENTATION names the
 * direction the tip points, so the body's lean is minus [vn.noteri.core.model.Lean].
 */
enum class LeanPose(@StringRes val label: Int, val bx: Float, val by: Float) {
    LEFT(R.string.cal_lean_left, -1f, 0f), RIGHT(R.string.cal_lean_right, 1f, 0f),
    TOWARD(R.string.cal_lean_toward, 0f, 1f), UPRIGHT(R.string.cal_lean_upright, 0f, 0f);

    /** The live dot is in this pose's zone: within [SPREAD_DEG] of its direction and really leaning, or really upright. */
    fun accepts(x: Float, y: Float): Boolean {
        val len = hypot(x, y)
        if (this == UPRIGHT) return len <= UPRIGHT_MAX
        return len in LEAN_MIN..LEAN_MAX && (x * bx + y * by) / len >= COS_SPREAD
    }

    companion object {
        const val UPRIGHT_MAX = 0.32f
        const val LEAN_MIN = 0.4f
        const val LEAN_MAX = 1.5f
        const val SPREAD_DEG = 45f
        private const val COS_SPREAD = 0.707f
    }
}

/** Tilt step after the five targets: the centre target once per [LeanPose]. [five] are the five taps with their leans. */
class LeanSession(private val base: PenOffset, private val five: List<LeanSample>, private val pxPerMm: Float) {
    private val taps = ArrayList<LeanSample>()
    val pose get() = LeanPose.entries.getOrNull(taps.size)
    val done get() = taps.size == LeanPose.entries.size
    val count get() = taps.size

    /** Counts [s] when the pen is held as asked; false = wrong lean, nothing recorded. */
    fun tap(s: LeanSample): Boolean {
        if (pose?.accepts(-s.hx, -s.hy) != true) return false
        taps += s
        return true
    }

    fun fit(): TiltTerm? = TiltFit.fit(base, five + taps, five.map { it.hx }.average().toFloat(), five.map { it.hy }.average().toFloat(), pxPerMm)

    companion object {
        /** A lean longer than this means the pen reports tilt (≈ 2°); fingers and rubber tips always say 0. */
        const val REPORTS = 0.035f
        fun reportsTilt(leans: List<LeanSample>) = leans.any { hypot(it.hx, it.hy) > REPORTS }
    }
}
