package vn.noteri.core.model

import androidx.compose.runtime.Immutable

/** Ink brushes. Order is the stable on-disk id (`ordinal`), append only. */
enum class InkTool { PEN, MARKER, HIGHLIGHTER }

/**
 * One committed stroke in page coordinates (points, 1pt = 1/72 inch). Plain data so it can be stored, tested and
 * imported without the Ink native library; the editor turns it into an `androidx.ink` Stroke for rendering.
 *
 * [points] is packed: [STRIDE] floats per input = x, y, elapsed ms, pressure (−1 = none), tilt rad (−1 = none),
 * orientation rad (−1 = none).
 */
@Immutable
class InkStroke(
    val id: Long,
    val tool: InkTool,
    val argb: Int,
    val size: Float,
    val points: FloatArray,
    val stylus: Boolean = true,
) {
    val count: Int get() = points.size / STRIDE
    fun x(i: Int) = points[i * STRIDE]
    fun y(i: Int) = points[i * STRIDE + 1]
    fun t(i: Int) = points[i * STRIDE + 2]
    fun pressure(i: Int) = points[i * STRIDE + 3]

    /** Axis-aligned bounds including half the brush size: left, top, right, bottom. Safe to read from any thread. */
    val bounds: FloatArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (i in 0 until count) {
            val x = x(i); val y = y(i)
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
        }
        val h = size / 2
        if (count == 0) floatArrayOf(0f, 0f, 0f, 0f) else floatArrayOf(l - h, t - h, r + h, b + h)
    }

    fun translated(dx: Float, dy: Float): InkStroke {
        val p = points.copyOf()
        for (i in 0 until count) { p[i * STRIDE] += dx; p[i * STRIDE + 1] += dy }
        return InkStroke(id, tool, argb, size, p, stylus)
    }

    override fun equals(other: Any?) = other is InkStroke && other.id == id && other.tool == tool &&
        other.argb == argb && other.size == size && other.stylus == stylus && other.points.contentEquals(points)

    override fun hashCode() = id.hashCode()

    companion object {
        const val STRIDE = 6
        const val NONE = -1f
    }
}

/** Content of one page that lives in `pages/<n>.ink`. Objects (P07) live beside it in `pages/<n>.json`. */
@Immutable
data class PageInk(val strokes: List<InkStroke> = emptyList()) {
    val isEmpty get() = strokes.isEmpty()
}
