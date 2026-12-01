package vn.noteri.feature.editor.select

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

/** "Hít căn chỉnh": [tol] page points for positions, [angleTol] radians for angles. */
enum class SnapLevel(val tol: Float, val angleTol: Float) {
    OFF(0f, 0f), MEDIUM(4f, 0.05f), STRONG(10f, 0.14f);

    companion object { fun of(i: Int) = entries.getOrElse(i) { MEDIUM } }
}

object Snapping {
    private const val STEP = (PI / 12).toFloat()      // 15°
    private const val QUARTER = (PI / 4).toFloat()    // 45°

    /** Snaps an angle to the nearest multiple of 45° (and, at [SnapLevel.STRONG], 15°) when close enough. */
    fun snapAngle(rad: Float, level: SnapLevel): Float {
        if (level == SnapLevel.OFF) return rad
        val q = round(rad / QUARTER) * QUARTER
        if (abs(rad - q) <= level.angleTol) return q
        if (level == SnapLevel.STRONG) {
            val s = round(rad / STEP) * STEP
            if (abs(rad - s) <= level.angleTol) return s
        }
        return rad
    }

    /** Rotation handle: snaps the final absolute angle [rad] to multiples of 15° within tolerance. */
    fun snapRotation(rad: Float, level: SnapLevel): Float {
        if (level == SnapLevel.OFF) return rad
        val s = round(rad / STEP) * STEP
        return if (abs(rad - s) <= max(level.angleTol, 0.08f)) s else rad
    }

    /** End point of a line from ([ax],[ay]) to ([bx],[by]) with its angle snapped; length kept. Returns packed x,y in [out]. */
    fun snapLineEnd(ax: Float, ay: Float, bx: Float, by: Float, level: SnapLevel, out: FloatArray) {
        val len = hypot(bx - ax, by - ay)
        val a = snapAngle(atan2(by - ay, bx - ax), level)
        out[0] = ax + len * cos(a); out[1] = ay + len * sin(a)
    }

    /** Box corner for a drag from the anchor: makes |w| = |h| (square/circle) when nearly so. */
    fun snapSquare(dx: Float, dy: Float, level: SnapLevel, out: FloatArray) {
        out[0] = dx; out[1] = dy
        if (level == SnapLevel.OFF) return
        val ax = abs(dx); val ay = abs(dy)
        if (abs(ax - ay) <= level.tol * 1.5f) {
            val m = (ax + ay) / 2
            out[0] = if (dx < 0) -m else m; out[1] = if (dy < 0) -m else m
        }
    }

    /**
     * Distance to add to a moving span so that one of its snap lines ([a], mid, [b]) meets one of [targets]. Returns 0
     * when nothing is within the tolerance. The smallest correction wins.
     */
    fun snapSpan(a: Float, b: Float, targets: FloatArray, count: Int, level: SnapLevel): Float {
        if (level == SnapLevel.OFF) return 0f
        var best = 0f; var bestAbs = Float.MAX_VALUE
        val lines = floatArrayOf(a, (a + b) / 2, b)
        for (l in lines) for (i in 0 until count) {
            val d = targets[i] - l
            if (abs(d) <= level.tol && abs(d) < bestAbs) { best = d; bestAbs = abs(d) }
        }
        return best
    }

    /** Snap targets for a selection bounding box: page edges/centre plus edges/centres of [others] bounds (4 floats each). */
    fun targets(pageW: Float, pageH: Float, others: List<FloatArray>, xs: FloatArray, ys: FloatArray): IntArray {
        var nx = 0; var ny = 0
        xs[nx++] = 0f; xs[nx++] = pageW / 2; xs[nx++] = pageW
        ys[ny++] = 0f; ys[ny++] = pageH / 2; ys[ny++] = pageH
        for (o in others) {
            if (nx + 3 > xs.size || ny + 3 > ys.size) break
            xs[nx++] = o[0]; xs[nx++] = (o[0] + o[2]) / 2; xs[nx++] = o[2]
            ys[ny++] = o[1]; ys[ny++] = (o[1] + o[3]) / 2; ys[ny++] = o[3]
        }
        return intArrayOf(nx, ny)
    }

    fun clampSize(v: Float, lo: Float, hi: Float) = min(max(v, lo), hi)
}
