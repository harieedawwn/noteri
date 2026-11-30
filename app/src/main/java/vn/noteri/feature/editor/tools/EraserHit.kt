package vn.noteri.feature.editor.tools

import vn.noteri.core.model.InkStroke

/**
 * Stroke eraser geometry in page points: a stroke is hit when any of its segments passes within
 * `radius + stroke.size / 2` of the eraser segment (x0,y0)→(x1,y1). Pure, allocation-free per test.
 */
object EraserHit {
    fun hits(s: InkStroke, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float): Boolean {
        val r = radius + s.size / 2
        val b = s.bounds
        if (maxOf(x0, x1) < b[0] - r || minOf(x0, x1) > b[2] + r || maxOf(y0, y1) < b[1] - r || minOf(y0, y1) > b[3] + r) return false
        val r2 = r * r
        if (s.count == 1) return segPointDist2(x0, y0, x1, y1, s.x(0), s.y(0)) <= r2
        for (i in 1 until s.count) {
            if (segSegDist2(x0, y0, x1, y1, s.x(i - 1), s.y(i - 1), s.x(i), s.y(i)) <= r2) return true
        }
        return false
    }

    /** Ids of strokes in [strokes] touched by the eraser segment. */
    fun collect(strokes: List<InkStroke>, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, out: MutableSet<Long>) {
        for (i in strokes.indices) {
            val s = strokes[i]
            if (s.id !in out && hits(s, x0, y0, x1, y1, radius)) out += s.id
        }
    }

    fun segPointDist2(ax: Float, ay: Float, bx: Float, by: Float, px: Float, py: Float): Float {
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
        val qx = ax + t * dx - px; val qy = ay + t * dy - py
        return qx * qx + qy * qy
    }

    fun segSegDist2(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float): Float {
        if (intersects(ax, ay, bx, by, cx, cy, dx, dy)) return 0f
        return minOf(
            minOf(segPointDist2(ax, ay, bx, by, cx, cy), segPointDist2(ax, ay, bx, by, dx, dy)),
            minOf(segPointDist2(cx, cy, dx, dy, ax, ay), segPointDist2(cx, cy, dx, dy, bx, by)),
        )
    }

    private fun cross(ox: Float, oy: Float, ax: Float, ay: Float, bx: Float, by: Float) =
        (ax - ox) * (by - oy) - (ay - oy) * (bx - ox)

    private fun intersects(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float): Boolean {
        val d1 = cross(cx, cy, dx, dy, ax, ay); val d2 = cross(cx, cy, dx, dy, bx, by)
        val d3 = cross(ax, ay, bx, by, cx, cy); val d4 = cross(ax, ay, bx, by, dx, dy)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }
}
