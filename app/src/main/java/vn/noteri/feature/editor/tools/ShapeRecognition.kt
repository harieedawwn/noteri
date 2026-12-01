package vn.noteri.feature.editor.tools

import vn.noteri.core.model.InkStroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Hold-to-shape: a stroke the pen rested on becomes a clean line, ellipse, rectangle, triangle or arrow
 * (replacing the stroke, same id, tool, colour and size). Returns null (keep the scribble) when no shape fits.
 */
object ShapeRecognition : ShapeRecognizer {
    private const val MIN_LEN = 14f
    private const val LINE_DEV = 0.06f        // max deviation / length
    private const val CLOSE = 0.28f           // end gap / bbox diagonal to count as closed
    private const val ELLIPSE_ERR = 0.12f     // mean radial error
    private const val POLY_ERR = 0.09f        // max distance to polygon / diagonal
    private const val STEP = 3.5f

    override fun recognize(stroke: InkStroke): InkStroke? {
        val pts = trimmedPoints(stroke)
        val n = pts.size / 2
        if (n < 4) return null
        var len = 0f
        for (i in 1 until n) len += hypot(pts[i * 2] - pts[i * 2 - 2], pts[i * 2 + 1] - pts[i * 2 - 1])
        if (len < MIN_LEN) return null
        val line = fitLine(pts, n, len)
        if (line != null) return build(stroke, line)
        val arrow = fitArrow(pts, n, len)
        if (arrow != null) return build(stroke, arrow)
        val closed = fitClosed(pts, n)
        if (closed != null) return build(stroke, closed)
        return null
    }

    /** x,y pairs of the stroke without the resting tail (points still within the hold radius of the end). */
    fun trimmedPoints(s: InkStroke): FloatArray {
        val n = s.count
        val ex = s.x(n - 1); val ey = s.y(n - 1)
        var end = n - 1
        val r2 = HoldToShape.STILL_RADIUS * HoldToShape.STILL_RADIUS
        while (end > 0) {
            val dx = s.x(end - 1) - ex; val dy = s.y(end - 1) - ey
            if (dx * dx + dy * dy > r2) break
            end--
        }
        val out = FloatArray((end + 1) * 2)
        for (i in 0..end) { out[i * 2] = s.x(i); out[i * 2 + 1] = s.y(i) }
        return out
    }

    // ---- fits (each returns a polyline x,y,x,y… or null) ----

    private fun fitLine(p: FloatArray, n: Int, len: Float): FloatArray? {
        val ax = p[0]; val ay = p[1]; val bx = p[(n - 1) * 2]; val by = p[(n - 1) * 2 + 1]
        val chord = hypot(bx - ax, by - ay)
        if (chord < MIN_LEN || chord < len * 0.85f) return null
        var dev = 0f
        for (i in 1 until n - 1) dev = max(dev, perp(p[i * 2], p[i * 2 + 1], ax, ay, bx, by))
        return if (dev <= chord * LINE_DEV) floatArrayOf(ax, ay, bx, by) else null
    }

    /** Shaft A→B followed by short head strokes back near B (A→B→C→B→D or A→B→C→D). */
    private fun fitArrow(p: FloatArray, n: Int, len: Float): FloatArray? {
        val tip = farthestFromStart(p, n)
        if (tip < 2 || tip >= n - 2) return null
        val ax = p[0]; val ay = p[1]; val bx = p[tip * 2]; val by = p[tip * 2 + 1]
        val shaft = hypot(bx - ax, by - ay)
        if (shaft < MIN_LEN * 2) return null
        var dev = 0f
        for (i in 1 until tip) dev = max(dev, perp(p[i * 2], p[i * 2 + 1], ax, ay, bx, by))
        if (dev > shaft * 0.08f) return null
        var tail = 0f
        var far = 0f
        for (i in tip + 1 until n) {
            tail += hypot(p[i * 2] - p[i * 2 - 2], p[i * 2 + 1] - p[i * 2 - 1])
            far = max(far, hypot(p[i * 2] - bx, p[i * 2 + 1] - by))
        }
        if (far < shaft * 0.08f || far > shaft * 0.5f || tail > shaft * 1.4f) return null
        // Wings: the two extreme excursions of the tail on each side of the shaft, mirrored for a clean head.
        val head = min(shaft * 0.28f, max(far, 10f))
        val a = atan2(by - ay, bx - ax)
        val spread = 0.5f
        return floatArrayOf(
            ax, ay, bx, by,
            bx - head * cos(a - spread), by - head * sin(a - spread), bx, by,
            bx - head * cos(a + spread), by - head * sin(a + spread),
        )
    }

    private fun fitClosed(p: FloatArray, n: Int): FloatArray? {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (i in 0 until n) { val x = p[i * 2]; val y = p[i * 2 + 1]; if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y }
        val w = r - l; val h = b - t
        val diag = hypot(w, h)
        if (w < MIN_LEN || h < MIN_LEN) return null
        if (hypot(p[0] - p[(n - 1) * 2], p[1] - p[(n - 1) * 2 + 1]) > diag * CLOSE) return null
        val cx = (l + r) / 2; val cy = (t + b) / 2

        // Polygon candidates first: they are stricter than the ellipse.
        val poly = simplify(p, n, diag * 0.1f)
        val v = poly.size / 2 - 1                 // vertices, without the repeated closing point
        val closedPoly = FloatArray(poly.size + 2).also { System.arraycopy(poly, 0, it, 0, poly.size); it[poly.size] = poly[0]; it[poly.size + 1] = poly[1] }
        if (v == 3 && polyError(p, n, closedPoly) <= diag * POLY_ERR) {
            return floatArrayOf(poly[0], poly[1], poly[2], poly[3], poly[4], poly[5], poly[0], poly[1])
        }
        if (v == 4 && polyError(p, n, closedPoly) <= diag * POLY_ERR) {
            return if (nearBoxCorners(poly, l, t, r, b, diag)) floatArrayOf(l, t, r, t, r, b, l, b, l, t)
            else floatArrayOf(poly[0], poly[1], poly[2], poly[3], poly[4], poly[5], poly[6], poly[7], poly[0], poly[1])
        }
        // Ellipse: mean deviation of the normalised radius.
        val a = w / 2; val bb = h / 2
        var err = 0f
        for (i in 0 until n) err += abs(hypot((p[i * 2] - cx) / a, (p[i * 2 + 1] - cy) / bb) - 1f)
        if (err / n > ELLIPSE_ERR) return null
        val out = FloatArray((ELLIPSE_PTS + 1) * 2)
        for (i in 0..ELLIPSE_PTS) {
            val ang = 2 * PI.toFloat() * i / ELLIPSE_PTS
            out[i * 2] = cx + a * cos(ang); out[i * 2 + 1] = cy + bb * sin(ang)
        }
        return out
    }

    private const val ELLIPSE_PTS = 48

    private fun nearBoxCorners(poly: FloatArray, l: Float, t: Float, r: Float, b: Float, diag: Float): Boolean {
        val cx = floatArrayOf(l, r, r, l); val cy = floatArrayOf(t, t, b, b)
        for (k in 0 until 4) {
            var best = Float.MAX_VALUE
            for (i in 0 until 4) best = min(best, hypot(poly[i * 2] - cx[k], poly[i * 2 + 1] - cy[k]))
            if (best > diag * 0.16f) return false
        }
        return true
    }

    /** Max distance from any sample to the closed polygon. */
    private fun polyError(p: FloatArray, n: Int, poly: FloatArray): Float {
        var worst = 0f
        val m = poly.size / 2
        for (i in 0 until n) {
            var best = Float.MAX_VALUE
            for (j in 0 until m - 1) best = min(best, vn.noteri.feature.editor.objects.Geom.segDist(p[i * 2], p[i * 2 + 1], poly[j * 2], poly[j * 2 + 1], poly[j * 2 + 2], poly[j * 2 + 3]))
            worst = max(worst, best)
        }
        return worst
    }

    /** Ramer–Douglas–Peucker over x,y pairs. */
    fun simplify(p: FloatArray, n: Int, eps: Float): FloatArray {
        val keep = BooleanArray(n)
        keep[0] = true; keep[n - 1] = true
        val stack = ArrayDeque<IntArray>()
        stack.addLast(intArrayOf(0, n - 1))
        while (stack.isNotEmpty()) {
            val (s, e) = stack.removeLast()
            var worst = 0f; var wi = -1
            for (i in s + 1 until e) {
                val d = perp(p[i * 2], p[i * 2 + 1], p[s * 2], p[s * 2 + 1], p[e * 2], p[e * 2 + 1])
                if (d > worst) { worst = d; wi = i }
            }
            if (wi >= 0 && worst > eps) { keep[wi] = true; stack.addLast(intArrayOf(s, wi)); stack.addLast(intArrayOf(wi, e)) }
        }
        val out = ArrayList<Float>()
        for (i in 0 until n) if (keep[i]) { out += p[i * 2]; out += p[i * 2 + 1] }
        return out.toFloatArray()
    }

    private fun farthestFromStart(p: FloatArray, n: Int): Int {
        var best = 0f; var bi = 0
        for (i in 1 until n) { val d = hypot(p[i * 2] - p[0], p[i * 2 + 1] - p[1]); if (d > best) { best = d; bi = i } }
        return bi
    }

    private fun perp(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax; val dy = by - ay
        val l = hypot(dx, dy)
        return if (l == 0f) hypot(px - ax, py - ay) else abs((px - ax) * dy - (py - ay) * dx) / l
    }

    /** Densifies [poly] (x,y pairs) every [STEP] points into a stroke with the original's identity. */
    private fun build(src: InkStroke, poly: FloatArray): InkStroke {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        xs += poly[0]; ys += poly[1]
        for (i in 1 until poly.size / 2) {
            val ax = poly[i * 2 - 2]; val ay = poly[i * 2 - 1]; val bx = poly[i * 2]; val by = poly[i * 2 + 1]
            val d = hypot(bx - ax, by - ay)
            val k = max(1, (d / STEP).toInt())
            for (j in 1..k) { xs += ax + (bx - ax) * j / k; ys += ay + (by - ay) * j / k }
        }
        val total = xs.size
        val out = FloatArray(total * InkStroke.STRIDE)
        val dur = src.t(src.count - 1) - src.t(0)
        for (i in 0 until total) {
            val o = i * InkStroke.STRIDE
            out[o] = xs[i]; out[o + 1] = ys[i]
            out[o + 2] = if (total > 1) dur * i / (total - 1) else 0f
            out[o + 3] = -1f; out[o + 4] = -1f; out[o + 5] = -1f
        }
        return InkStroke(src.id, src.tool, src.argb, src.size, out, src.stylus)
    }
}
