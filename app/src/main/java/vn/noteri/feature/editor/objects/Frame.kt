package vn.noteri.feature.editor.objects

import android.graphics.Matrix
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Rotated rectangle in page points: top-left [x],[y], size [w]×[h], [rot] radians about the centre.
 * Pure math (no Android types besides Matrix helpers) so hit tests are unit-tested on the JVM.
 */
@Serializable
data class Frame(val x: Float, val y: Float, val w: Float, val h: Float, val rot: Float = 0f) {
    val cx get() = x + w / 2
    val cy get() = y + h / 2

    /** True when ([px],[py]) lies inside the frame grown by [pad] on every side. */
    fun contains(px: Float, py: Float, pad: Float = 0f): Boolean {
        val dx = px - cx; val dy = py - cy
        val c = cos(-rot); val s = sin(-rot)
        val lx = dx * c - dy * s; val ly = dx * s + dy * c
        return abs(lx) <= w / 2 + pad && abs(ly) <= h / 2 + pad
    }

    /** Local (unrotated, centre-origin) coordinates of a page point. */
    fun localX(px: Float, py: Float): Float = (px - cx) * cos(-rot) - (py - cy) * sin(-rot)
    fun localY(px: Float, py: Float): Float = (px - cx) * sin(-rot) + (py - cy) * cos(-rot)

    /** Fills [out] with the four corners TL, TR, BR, BL (8 floats) after rotation. */
    fun corners(out: FloatArray) {
        val c = cos(rot); val s = sin(rot)
        val hw = w / 2; val hh = h / 2
        for (i in 0 until 4) {
            val lx = if (i == 0 || i == 3) -hw else hw
            val ly = if (i < 2) -hh else hh
            out[i * 2] = cx + lx * c - ly * s
            out[i * 2 + 1] = cy + lx * s + ly * c
        }
    }

    /** Axis-aligned bounds of the rotated frame into [out] = left, top, right, bottom. */
    fun bounds(out: FloatArray) {
        val c = cos(rot); val s = sin(rot)
        val ex = abs(w / 2 * c) + abs(h / 2 * s)
        val ey = abs(w / 2 * s) + abs(h / 2 * c)
        out[0] = cx - ex; out[1] = cy - ey; out[2] = cx + ex; out[3] = cy + ey
    }

    fun transformed(t: SelTransform): Frame {
        val ncx = t.mapX(cx, cy); val ncy = t.mapY(cx, cy)
        val nw = w * t.s; val nh = h * t.s
        return Frame(ncx - nw / 2, ncy - nh / 2, nw, nh, rot + t.a)
    }

    /** New size with the (rotated) top-left corner kept in place, so text does not move while more is typed below it. */
    fun grown(nw: Float, nh: Float): Frame {
        val c = cos(rot); val s = sin(rot); val dx = (nw - w) / 2; val dy = (nh - h) / 2
        val ncx = cx + dx * c - dy * s; val ncy = cy + dx * s + dy * c
        return Frame(ncx - nw / 2, ncy - nh / 2, nw, nh, rot)
    }

    fun withSize(nw: Float, nh: Float) = Frame(cx - nw / 2, cy - nh / 2, nw, nh, rot)
    fun withTopLeft(nx: Float, ny: Float) = Frame(nx, ny, w, h, rot)
}

/**
 * A live move/scale/rotate of a selection: p' = pivot + d + s·R(a)·(p − pivot). Mutable and reused while the pen
 * drags (no allocation per move); [apply] helpers build new immutable objects only when the gesture ends.
 */
class SelTransform {
    var px = 0f; var py = 0f
    var dx = 0f; var dy = 0f
    var s = 1f
    var a = 0f
    private var cosA = 1f; private var sinA = 0f

    val isIdentity get() = dx == 0f && dy == 0f && s == 1f && a == 0f

    fun reset(pivotX: Float = 0f, pivotY: Float = 0f) { px = pivotX; py = pivotY; dx = 0f; dy = 0f; s = 1f; a = 0f; cosA = 1f; sinA = 0f }

    fun set(pivotX: Float, pivotY: Float, dx: Float, dy: Float, scale: Float, angle: Float) {
        px = pivotX; py = pivotY; this.dx = dx; this.dy = dy; s = scale; a = angle
        cosA = cos(angle); sinA = sin(angle)
    }

    fun mapX(x: Float, y: Float) = px + dx + s * (cosA * (x - px) - sinA * (y - py))
    fun mapY(x: Float, y: Float) = py + dy + s * (sinA * (x - px) + cosA * (y - py))

    fun toMatrix(m: Matrix) {
        m.setTranslate(-px, -py)
        m.postScale(s, s)
        m.postRotate(Math.toDegrees(a.toDouble()).toFloat())
        m.postTranslate(px + dx, py + dy)
    }

    companion object {
        fun move(dx: Float, dy: Float) = SelTransform().also { it.set(0f, 0f, dx, dy, 1f, 0f) }
    }
}

/** Small geometry helpers shared by object hit tests. */
object Geom {
    fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
        return hypot(ax + t * dx - px, ay + t * dy - py)
    }

    /** Ray-casting point-in-polygon; [poly] = x0,y0,x1,y1,… with [n] points. */
    fun inPolygon(poly: FloatArray, n: Int, x: Float, y: Float): Boolean {
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val xi = poly[i * 2]; val yi = poly[i * 2 + 1]; val xj = poly[j * 2]; val yj = poly[j * 2 + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }
}
