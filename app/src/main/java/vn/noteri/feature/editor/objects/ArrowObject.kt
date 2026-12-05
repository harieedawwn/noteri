package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class ArrowStyle { STRAIGHT, CURVE, POLYLINE }
enum class HeadStyle { NONE, OPEN, FILLED }

/**
 * Arrow through [pts] (x,y pairs, at least 2). STRAIGHT uses the first and last point, CURVE bends through the
 * middle point (quadratic), POLYLINE joins every point. The head sits on the last point.
 */
@Serializable
@SerialName("arrow")
class ArrowObj(
    override val id: Long,
    val pts: FloatArray,
    val style: ArrowStyle = ArrowStyle.STRAIGHT,
    val head: HeadStyle = HeadStyle.OPEN,
    val argb: Int,
    val width: Float = 2.5f,
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    val count get() = pts.size / 2

    fun copyWith(
        id: Long = this.id, pts: FloatArray = this.pts, style: ArrowStyle = this.style, head: HeadStyle = this.head,
        argb: Int = this.argb, width: Float = this.width, locked: Boolean = this.locked, meta: ObjMeta = this.meta,
    ) = ArrowObj(id, pts, style, head, argb, width, locked, meta)

    override fun bounds(out: FloatArray) {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (i in 0 until count) {
            val x = pts[i * 2]; val y = pts[i * 2 + 1]
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
        }
        val g = width / 2 + headLength() / 2
        out[0] = l - g; out[1] = t - g; out[2] = r + g; out[3] = b + g
    }

    fun headLength() = if (head == HeadStyle.NONE) 0f else width * 4f + 6f

    override fun hit(x: Float, y: Float, pad: Float): Boolean {
        val reach = pad + width / 2 + 4f
        if (style == ArrowStyle.CURVE && count >= 3) {
            var px = pts[0]; var py = pts[1]
            for (i in 1..CURVE_STEPS) {
                val t = i / CURVE_STEPS.toFloat()
                val nx = quadX(t); val ny = quadY(t)
                if (Geom.segDist(x, y, px, py, nx, ny) <= reach) return true
                px = nx; py = ny
            }
            return false
        }
        val last = if (style == ArrowStyle.POLYLINE) count - 1 else 1
        if (style != ArrowStyle.POLYLINE) return Geom.segDist(x, y, pts[0], pts[1], pts[(count - 1) * 2], pts[(count - 1) * 2 + 1]) <= reach
        for (i in 0 until last) if (Geom.segDist(x, y, pts[i * 2], pts[i * 2 + 1], pts[i * 2 + 2], pts[i * 2 + 3]) <= reach) return true
        return false
    }

    /** Quadratic through the first, middle and last point (the middle one is the control point). */
    fun quadX(t: Float): Float {
        val mid = (count - 1) / 2
        val u = 1 - t
        return u * u * pts[0] + 2 * u * t * pts[mid * 2] + t * t * pts[(count - 1) * 2]
    }
    fun quadY(t: Float): Float {
        val mid = (count - 1) / 2
        val u = 1 - t
        return u * u * pts[1] + 2 * u * t * pts[mid * 2 + 1] + t * t * pts[(count - 1) * 2 + 1]
    }

    override fun transformed(t: SelTransform): ArrowObj {
        val p = FloatArray(pts.size)
        for (i in 0 until count) { p[i * 2] = t.mapX(pts[i * 2], pts[i * 2 + 1]); p[i * 2 + 1] = t.mapY(pts[i * 2], pts[i * 2 + 1]) }
        return copyWith(pts = p, width = width * t.s)
    }

    override fun withId(id: Long) = copyWith(id = id)
    override fun withLocked(locked: Boolean) = copyWith(locked = locked)
    override fun withMeta(meta: ObjMeta) = copyWith(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copyWith(argb = argb)

    private companion object { const val CURVE_STEPS = 14 }
}

object ArrowType : ObjectType<ArrowObj> {
    override val id = "arrow"
    private val lineLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND } }
    private val line: Paint get() = lineLocal.get()
    private val pathLocal = PerThread { Path() }
    private val path: Path get() = pathLocal.get()

    override fun draw(canvas: Canvas, o: ArrowObj, ctx: ObjectContext) {
        if (o.count < 2) return
        line.color = o.argb; line.strokeWidth = o.width
        val n = o.count
        val ex = o.pts[(n - 1) * 2]; val ey = o.pts[(n - 1) * 2 + 1]
        var tx: Float; var ty: Float   // tangent direction arriving at the tip
        path.rewind()
        path.moveTo(o.pts[0], o.pts[1])
        when {
            o.style == ArrowStyle.CURVE && n >= 3 -> {
                val m = (n - 1) / 2
                path.quadTo(o.pts[m * 2], o.pts[m * 2 + 1], ex, ey)
                tx = ex - o.pts[m * 2]; ty = ey - o.pts[m * 2 + 1]
            }
            o.style == ArrowStyle.POLYLINE -> {
                for (i in 1 until n) path.lineTo(o.pts[i * 2], o.pts[i * 2 + 1])
                tx = ex - o.pts[(n - 2) * 2]; ty = ey - o.pts[(n - 2) * 2 + 1]
            }
            else -> { path.lineTo(ex, ey); tx = ex - o.pts[0]; ty = ey - o.pts[1] }
        }
        if (hypot(tx, ty) < 0.01f) { tx = ex - o.pts[0]; ty = ey - o.pts[1] }
        canvas.drawPath(path, line)
        ArrowHeads.draw(canvas, ex, ey, atan2(ty, tx), o.head, o.width, o.argb)
    }
}

/** The tip of an arrow, shared by [ArrowObj] and the mind-map edges. [angle] is the direction of travel. */
object ArrowHeads {
    private val lineLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND } }
    private val line: Paint get() = lineLocal.get()
    private val fillLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val fill: Paint get() = fillLocal.get()
    private val pathLocal = PerThread { Path() }
    private val path: Path get() = pathLocal.get()
    private const val SPREAD = 0.45f

    fun length(head: HeadStyle, width: Float) = if (head == HeadStyle.NONE) 0f else width * 4f + 6f

    fun draw(canvas: Canvas, ex: Float, ey: Float, angle: Float, head: HeadStyle, width: Float, argb: Int) {
        if (head == HeadStyle.NONE) return
        val len = length(head, width)
        val lx = ex - len * cos(angle - SPREAD); val ly = ey - len * sin(angle - SPREAD)
        val rx = ex - len * cos(angle + SPREAD); val ry = ey - len * sin(angle + SPREAD)
        path.rewind()
        if (head == HeadStyle.FILLED) {
            fill.color = argb
            path.moveTo(ex, ey); path.lineTo(lx, ly); path.lineTo(rx, ry); path.close()
            canvas.drawPath(path, fill)
        } else {
            line.color = argb; line.strokeWidth = width
            path.moveTo(lx, ly); path.lineTo(ex, ey); path.lineTo(rx, ry)
            canvas.drawPath(path, line)
        }
    }
}
