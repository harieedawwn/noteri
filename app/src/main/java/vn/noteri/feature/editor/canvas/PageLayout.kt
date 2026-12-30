package vn.noteri.feature.editor.canvas

import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize

/**
 * Vertical column of pages in world units (points). Every page of a notebook has the same width; heights follow
 * the paper aspect, except INFINITE paper whose single page grows ([growTo]).
 */
class PageLayout(val paper: Paper, pageCount: Int, val gap: Float = GAP_PT) {
    val width = PAGE_W
    private val baseHeight = PAGE_W / paper.aspect
    private var heights = FloatArray(pageCount) { baseHeight }
    private var tops = FloatArray(pageCount)
    val infinite get() = paper.size == PaperSize.INFINITE

    init { relayout() }

    val count get() = heights.size
    fun top(i: Int) = tops[i]
    fun height(i: Int) = heights[i]
    fun bottom(i: Int) = tops[i] + heights[i]
    val totalHeight get() = if (count == 0) 0f else bottom(count - 1)

    /** [keepHeights]: known page heights, 0 = the height of the paper (endless paper: as far as it has grown). */
    fun setCount(n: Int, keepHeights: FloatArray? = null) {
        heights = FloatArray(n) { i -> keepHeights?.getOrNull(i)?.takeIf { it > 0f } ?: heights.getOrNull(i)?.takeIf { infinite } ?: baseHeight }
        tops = FloatArray(n)
        relayout()
    }

    fun heightsCopy() = heights.copyOf()

    /** Index of the page containing world y, or the nearest page if y falls in a gap/outside. */
    fun pageAt(wy: Float): Int {
        if (count == 0) return 0
        for (i in 0 until count) if (wy < bottom(i) + gap / 2) return i
        return count - 1
    }

    /** First and last page touching world rows [y0, y1], packed as (first shl 16) or last. */
    fun visibleRange(y0: Float, y1: Float, out: IntArray) {
        var first = -1; var last = -1
        for (i in 0 until count) {
            if (bottom(i) >= y0 && top(i) <= y1) { if (first < 0) first = i; last = i }
        }
        out[0] = first; out[1] = last
    }

    /**
     * INFINITE paper: when ink reaches within one [screenWorldH] of the bottom, grow the page by one screen.
     * Returns true if the layout changed.
     */
    fun growTo(page: Int, inkBottom: Float, screenWorldH: Float): Boolean {
        if (!infinite || page !in 0 until count) return false
        val local = inkBottom - top(page)
        if (local < heights[page] - screenWorldH) return false
        heights[page] = local + screenWorldH * 2
        relayout()
        return true
    }

    private fun relayout() {
        var y = 0f
        for (i in heights.indices) { tops[i] = y; y += heights[i] + gap }
    }

    companion object {
        /** Same page width as LibraryRepository (A4 in points). */
        const val PAGE_W = 595f
        /** ≈ 16dp at fit-width on a phone. */
        const val GAP_PT = 24f
    }
}
