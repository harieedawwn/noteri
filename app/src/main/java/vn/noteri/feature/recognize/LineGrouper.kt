package vn.noteri.feature.recognize

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool

/**
 * Splits a page into lines of handwriting, because the recogniser reads one line at a time. A stroke joins the
 * current line when its vertical range overlaps the line's by more than half of the smaller of the two heights;
 * small marks (tone marks, dots) instead join the nearest line they sit over.
 * Highlighter strokes are not text and are skipped. Lines come back top to bottom, strokes left to right.
 */
object LineGrouper {
    class Line(val strokes: List<InkStroke>, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
    }

    fun group(strokes: List<InkStroke>): List<Line> {
        val ink = strokes.filter { it.tool != InkTool.HIGHLIGHTER && it.count > 0 }
        if (ink.isEmpty()) return emptyList()
        // Vietnamese tone marks and hooks are small strokes floating above or below the letter. Splitting by vertical
        // overlap alone makes every "á ồ ạ ị" a line of its own, so small strokes are placed after the lines are found.
        val heights = ink.map { b(it)[3] - b(it)[1] }.sorted()
        val upperHalf = heights.subList(heights.size / 2, heights.size)
        val smallBelow = upperHalf[upperHalf.size / 2] * SMALL_FRACTION
        val (marks, body) = ink.partition { b(it)[3] - b(it)[1] < smallBelow && ink.size > 1 }
        val lines = ArrayList<MutableList<InkStroke>>()
        val ranges = ArrayList<FloatArray>() // top, bottom per line
        fun place(s: InkStroke) {
            val sb = b(s)
            val i = ranges.indexOfFirst { r -> overlap(r[0], r[1], sb[1], sb[3]) }
            if (i < 0) { lines += mutableListOf(s); ranges += floatArrayOf(sb[1], sb[3]) }
            else { lines[i] += s; ranges[i][0] = minOf(ranges[i][0], sb[1]); ranges[i][1] = maxOf(ranges[i][1], sb[3]) }
        }
        body.sortedBy { b(it)[1] + b(it)[3] }.forEach(::place)
        val stray = ArrayList<InkStroke>()
        for (m in marks) {
            val mb = b(m)
            val cy = (mb[1] + mb[3]) / 2; val cx = (mb[0] + mb[2]) / 2
            var best = -1; var bestGap = Float.MAX_VALUE
            for (i in lines.indices) {
                val l = lines[i]
                val left = l.minOf { b(it)[0] }; val right = l.maxOf { b(it)[2] }
                if (cx < left - REACH * (ranges[i][1] - ranges[i][0]) || cx > right + REACH * (ranges[i][1] - ranges[i][0])) continue
                val gap = when { cy < ranges[i][0] -> ranges[i][0] - cy; cy > ranges[i][1] -> cy - ranges[i][1]; else -> 0f }
                if (gap <= REACH * (ranges[i][1] - ranges[i][0]) && gap < bestGap) { best = i; bestGap = gap }
            }
            if (best < 0) stray += m else lines[best] += m
        }
        // A mark with no line near it (a lone dot or a note on its own) is still ink: group it like any other stroke.
        stray.sortedBy { b(it)[1] + b(it)[3] }.forEach(::place)
        return lines.map { l ->
            val sorted = l.sortedBy { b(it)[0] }
            Line(sorted, sorted.minOf { b(it)[0] }, sorted.minOf { b(it)[1] }, sorted.maxOf { b(it)[2] }, sorted.maxOf { b(it)[3] })
        }.sortedBy { it.top }
    }

    private const val SMALL_FRACTION = 0.6f
    /** How far (in line heights) a small mark may sit from a line and still belong to it. */
    private const val REACH = 1.0f

    private fun b(s: InkStroke) = s.bounds

    private fun overlap(t1: Float, b1: Float, t2: Float, b2: Float): Boolean {
        val common = minOf(b1, b2) - maxOf(t1, t2)
        val smaller = minOf(b1 - t1, b2 - t2).coerceAtLeast(1f)
        return common > smaller * 0.5f
    }
}
