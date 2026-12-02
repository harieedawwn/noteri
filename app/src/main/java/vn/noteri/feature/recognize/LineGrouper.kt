package vn.noteri.feature.recognize

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool

/**
 * Splits a page into lines of handwriting, because the recogniser reads one line at a time. A stroke joins the
 * current line when its vertical range overlaps the line's by more than half of the smaller of the two heights.
 * Highlighter strokes are not text and are skipped. Lines come back top to bottom, strokes left to right.
 */
object LineGrouper {
    class Line(val strokes: List<InkStroke>, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
    }

    fun group(strokes: List<InkStroke>): List<Line> {
        val ink = strokes.filter { it.tool != InkTool.HIGHLIGHTER && it.count > 0 }
            .sortedBy { b(it)[1] + b(it)[3] }
        val lines = ArrayList<MutableList<InkStroke>>()
        val ranges = ArrayList<FloatArray>() // top, bottom per line
        for (s in ink) {
            val sb = b(s)
            val i = ranges.indexOfFirst { r -> overlap(r[0], r[1], sb[1], sb[3]) }
            if (i < 0) { lines += mutableListOf(s); ranges += floatArrayOf(sb[1], sb[3]) }
            else { lines[i] += s; ranges[i][0] = minOf(ranges[i][0], sb[1]); ranges[i][1] = maxOf(ranges[i][1], sb[3]) }
        }
        return lines.map { l ->
            val sorted = l.sortedBy { b(it)[0] }
            Line(sorted, sorted.minOf { b(it)[0] }, sorted.minOf { b(it)[1] }, sorted.maxOf { b(it)[2] }, sorted.maxOf { b(it)[3] })
        }.sortedBy { it.top }
    }

    private fun b(s: InkStroke) = s.bounds

    private fun overlap(t1: Float, b1: Float, t2: Float, b2: Float): Boolean {
        val common = minOf(b1, b2) - maxOf(t1, t2)
        val smaller = minOf(b1 - t1, b2 - t2).coerceAtLeast(1f)
        return common > smaller * 0.5f
    }
}
