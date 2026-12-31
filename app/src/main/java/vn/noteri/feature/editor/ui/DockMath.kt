package vn.noteri.feature.editor.ui

import androidx.compose.ui.unit.IntSize
import vn.noteri.core.data.settings.DockPos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure placement maths of the dock (unit-tested): where it sits for a [DockPos], and which [DockPos] a drop means. */
object DockMath {
    /** Top-left of a dock of [w]×[h] inside a [boxW]×[boxH] area with [margin] px of room, [bottomMargin] under a bottom dock. */
    fun place(pos: DockPos, w: Int, h: Int, boxW: Int, boxH: Int, margin: Int, bottomMargin: Int, out: IntArray) {
        when (pos.edge) {
            -1 -> { out[0] = margin; out[1] = (pos.frac * boxH - h / 2f).roundToInt() }
            1 -> { out[0] = boxW - w - margin; out[1] = (pos.frac * boxH - h / 2f).roundToInt() }
            DockPos.TOP -> { out[0] = (pos.frac * boxW - w / 2f).roundToInt(); out[1] = margin }
            DockPos.FLOAT -> { out[0] = (pos.frac * boxW - w / 2f).roundToInt(); out[1] = (pos.fracY * boxH - h / 2f).roundToInt() }
            else -> { out[0] = (pos.frac * boxW - w / 2f).roundToInt(); out[1] = boxH - h - bottomMargin }
        }
        out[0] = out[0].coerceIn(margin, (boxW - w - margin).coerceAtLeast(margin))
        out[1] = out[1].coerceIn(margin, (boxH - h - margin).coerceAtLeast(margin))
    }

    /** Where the lone cursor ([small]) sits so that it covers the start of an open dock at ([x],[y]). */
    fun fold(edge: Int, x: Int, y: Int, small: IntSize, box: IntSize): DockPos = centred(edge, x + small.width / 2f, y + small.height / 2f, box)

    /** The open dock of [size] whose start covers the lone cursor at [at], moved only as far as the screen needs. */
    fun unfold(at: DockPos, small: IntSize, size: IntSize, box: IntSize, margin: Int, bottomMargin: Int): DockPos {
        val w = min(size.width, box.width - 2 * margin); val h = min(size.height, box.height - 2 * margin)
        val out = IntArray(2)
        place(at, small.width, small.height, box.width, box.height, margin, bottomMargin, out)
        val x = out[0].coerceIn(margin, max(margin, box.width - w - margin)); val y = out[1].coerceIn(margin, max(margin, box.height - h - margin))
        return centred(at.edge, x + w / 2f, y + h / 2f, box)
    }

    private fun centred(edge: Int, cx: Float, cy: Float, box: IntSize): DockPos {
        val fx = cx / box.width; val fy = cy / box.height
        return when (edge) { -1, 1 -> DockPos(edge, fy); DockPos.FLOAT -> DockPos(edge, fx, fy); else -> DockPos(edge, fx) }
    }

    /**
     * Where the dock lands when the finger lets go at ([x],[y]) moving at ([vx],[vy]) px/s: a fling of at least [fling]
     * goes to the edge it points at; otherwise the nearest edge within [zone], or floating right there. The edge it is
     * leaving ([from]) keeps it a little longer ([stick] px), so sliding along the bottom does not flip into a corner.
     */
    fun drop(x: Float, y: Float, boxW: Int, boxH: Int, vx: Float = 0f, vy: Float = 0f, fling: Float = Float.MAX_VALUE,
        zone: Float = min(boxW, boxH) * ZONE, from: Int = DockPos.FLOAT, stick: Float = 0f): DockPos {
        val px = x.coerceIn(0f, boxW.toFloat()); val py = y.coerceIn(0f, boxH.toFloat())
        if (hypot(vx, vy) >= fling) {
            val tx = if (vx > 0) (boxW - px) / vx else if (vx < 0) -px / vx else Float.MAX_VALUE
            val ty = if (vy > 0) (boxH - py) / vy else if (vy < 0) -py / vy else Float.MAX_VALUE
            return if (tx <= ty) at(if (vx > 0) 1 else -1, 0f, py + vy * tx, boxW, boxH)
            else at(if (vy > 0) 0 else DockPos.TOP, px + vx * ty, 0f, boxW, boxH)
        }
        var edge = DockPos.FLOAT; var best = Float.MAX_VALUE
        for (e in EDGES) {
            val d = when (e) { -1 -> px; 1 -> boxW - px; DockPos.TOP -> py; else -> boxH - py } - if (e == from) stick else 0f
            if (d <= zone && d < best) { best = d; edge = e }
        }
        return at(edge, px, py, boxW, boxH)
    }

    private fun at(edge: Int, x: Float, y: Float, boxW: Int, boxH: Int): DockPos {
        val fx = (x / boxW).coerceIn(0f, 1f); val fy = (y / boxH).coerceIn(0.05f, 0.95f)
        return when (edge) { -1, 1 -> DockPos(edge, fy); DockPos.FLOAT -> DockPos(edge, fx, fy); else -> DockPos(edge, fx) }
    }

    /**
     * Top-left of a panel of [w]×[h] next to the dock rectangle ([dx],[dy],[dw],[dh]): inwards from its edge; above a
     * floating dock when it fits there, else below.
     */
    fun beside(pos: DockPos, dx: Int, dy: Int, dw: Int, dh: Int, w: Int, h: Int, boxW: Int, boxH: Int, gap: Int, margin: Int, out: IntArray) {
        val cx = dx + (dw - w) / 2; val cy = dy + (dh - h) / 2
        when (pos.edge) {
            -1 -> { out[0] = dx + dw + gap; out[1] = cy }
            1 -> { out[0] = dx - gap - w; out[1] = cy }
            DockPos.TOP -> { out[0] = cx; out[1] = dy + dh + gap }
            DockPos.FLOAT -> { out[0] = cx; out[1] = if (dy - gap - h >= margin || dy >= boxH - dy - dh) dy - gap - h else dy + dh + gap }
            else -> { out[0] = cx; out[1] = dy - gap - h }
        }
        out[0] = out[0].coerceIn(margin, max(margin, boxW - w - margin))
        out[1] = out[1].coerceIn(margin, max(margin, boxH - h - margin))
    }

    private val EDGES = intArrayOf(-1, 1, 0, DockPos.TOP)
    /** Default edge zone as a share of the shorter side. */
    const val ZONE = 0.22f
}
