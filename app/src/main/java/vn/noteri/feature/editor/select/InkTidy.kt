package vn.noteri.feature.editor.select

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.canvas.StrokeRefine
import vn.noteri.feature.editor.input.WritingFeel
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lasso "Làm thẳng dòng" and "Làm gọn" on handwritten strokes (inspired by Smart Script's Straighten/Refine).
 * Straighten fits a line through the stroke centres (PCA), rotates the selection level about its centre, then
 * nudges each word (strokes grouped by horizontal gaps, so accents move with their letters) onto that line.
 * Pure; returns the changed strokes with the same ids.
 */
object InkTidy {
    /** Lines tilted more than this are left alone (probably not one line of text). */
    const val MAX_TILT_DEG = 30f
    /** Words gap: a horizontal gap wider than this × the median stroke height starts a new word. */
    const val WORD_GAP = 0.6f
    /** A word moves at most this × the median height towards the line. */
    const val MAX_NUDGE = 0.5f

    fun straighten(strokes: List<InkStroke>): List<InkStroke> {
        if (strokes.size < 2) return strokes
        var sw = 0f; var mx = 0f; var my = 0f
        for (s in strokes) { val w = weight(s); sw += w; mx += w * cx(s); my += w * cy(s) }
        mx /= sw; my /= sw
        var sxx = 0f; var sxy = 0f; var syy = 0f
        for (s in strokes) {
            val w = weight(s); val dx = cx(s) - mx; val dy = cy(s) - my
            sxx += w * dx * dx; sxy += w * dx * dy; syy += w * dy * dy
        }
        val angle = 0.5f * atan2(2 * sxy, sxx - syy)
        if (abs(Math.toDegrees(angle.toDouble())) > MAX_TILT_DEG || sxx < syy) return strokes
        val c = cos(-angle); val sn = sin(-angle)
        val rotated = strokes.map { s -> mapPoints(s) { x, y -> floatArrayOf(mx + (x - mx) * c - (y - my) * sn, my + (x - mx) * sn + (y - my) * c) } }
        val heights = rotated.map { it.bounds[3] - it.bounds[1] }.sorted()
        val h = heights[heights.size / 2].coerceAtLeast(1f)
        val order = rotated.indices.sortedBy { rotated[it].bounds[0] }
        val out = rotated.toMutableList()
        var word = ArrayList<Int>()
        var right = -Float.MAX_VALUE
        fun flush() {
            if (word.isEmpty()) return
            val centres = word.map { cy(rotated[it]) }.sorted()
            val dy = (my - centres[centres.size / 2]).coerceIn(-MAX_NUDGE * h, MAX_NUDGE * h)
            for (i in word) out[i] = rotated[i].translated(0f, dy)
            word = ArrayList()
        }
        for (i in order) {
            val b = rotated[i].bounds
            if (word.isNotEmpty() && b[0] - right > WORD_GAP * h) flush()
            word += i; right = maxOf(right, b[2])
        }
        flush()
        return out
    }

    /** Stronger micro-refine: smoother curves, still the user's own letters. */
    fun neaten(strokes: List<InkStroke>): List<InkStroke> =
        strokes.map { StrokeRefine.refine(it, WritingFeel.NEATEN_MAX_SHIFT, WritingFeel.NEATEN_PASSES) }

    private fun weight(s: InkStroke) = (s.bounds[2] - s.bounds[0]).coerceAtLeast(1f)
    private fun cx(s: InkStroke) = (s.bounds[0] + s.bounds[2]) / 2
    private fun cy(s: InkStroke) = (s.bounds[1] + s.bounds[3]) / 2

    private inline fun mapPoints(s: InkStroke, f: (Float, Float) -> FloatArray): InkStroke {
        val p = s.points.copyOf()
        for (i in 0 until s.count) {
            val o = i * InkStroke.STRIDE
            val r = f(p[o], p[o + 1]); p[o] = r[0]; p[o + 1] = r[1]
        }
        return InkStroke(s.id, s.tool, s.argb, s.size, p, s.stylus)
    }
}
