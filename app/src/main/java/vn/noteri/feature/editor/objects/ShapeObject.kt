package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Plain shapes. A LINE is the local x axis of [ShapeObj.frame] (height 0), so it rotates like any frame. */
enum class ShapeKind { LINE, ELLIPSE, RECT, TRIANGLE }

@Serializable
@SerialName("shape")
data class ShapeObj(
    override val id: Long,
    val kind: ShapeKind,
    val frame: Frame,
    val argb: Int,
    val width: Float = 2.5f,
    /** 0 = no fill. */
    val fillArgb: Int = 0,
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) {
        frame.bounds(out)
        val g = width / 2
        out[0] -= g; out[1] -= g; out[2] += g; out[3] += g
    }

    override fun hit(x: Float, y: Float, pad: Float): Boolean {
        val lx = frame.localX(x, y); val ly = frame.localY(x, y)
        val hw = frame.w / 2; val hh = frame.h / 2
        val reach = pad + width / 2 + EDGE_SLOP
        val filled = fillArgb != 0
        return when (kind) {
            ShapeKind.LINE -> Geom.segDist(lx, ly, -hw, 0f, hw, 0f) <= reach
            ShapeKind.RECT -> {
                val dx = abs(lx) - hw; val dy = abs(ly) - hh
                val outside = hypot(max(dx, 0f), max(dy, 0f))
                if (outside > 0f) outside <= reach else filled || -max(dx, dy) <= reach
            }
            ShapeKind.ELLIPSE -> {
                if (hw <= 0f || hh <= 0f) return false
                val r = hypot(lx / hw, ly / hh)
                val d = abs(r - 1f) * minOf(hw, hh)
                if (r < 1f) filled || d <= reach else d <= reach
            }
            ShapeKind.TRIANGLE -> {
                val d = minOf(
                    Geom.segDist(lx, ly, 0f, -hh, hw, hh), Geom.segDist(lx, ly, hw, hh, -hw, hh), Geom.segDist(lx, ly, -hw, hh, 0f, -hh),
                )
                d <= reach || (filled && inTriangle(lx, ly))
            }
        }
    }

    private fun inTriangle(lx: Float, ly: Float): Boolean {
        val hw = frame.w / 2; val hh = frame.h / 2
        if (ly < -hh || ly > hh || hh == 0f) return false
        val half = hw * (ly + hh) / (2 * hh)
        return abs(lx) <= half
    }

    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t), width = width * t.s)
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copy(argb = argb, fillArgb = if (fillArgb != 0) (argb and 0xFFFFFF) or (fillArgb and 0xFF000000.toInt()) else 0)

    private companion object { const val EDGE_SLOP = 4f }
}

object ShapeType : ObjectType<ShapeObj> {
    override val id = "shape"
    private val strokeLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND } }
    private val stroke: Paint get() = strokeLocal.get()
    private val fillLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val fill: Paint get() = fillLocal.get()
    private val pathLocal = PerThread { Path() }
    private val path: Path get() = pathLocal.get()

    override fun draw(canvas: Canvas, o: ShapeObj, ctx: ObjectContext) {
        val f = o.frame
        stroke.color = o.argb; stroke.strokeWidth = o.width
        canvas.save()
        canvas.translate(f.cx, f.cy)
        canvas.rotate(Math.toDegrees(f.rot.toDouble()).toFloat())
        val hw = f.w / 2; val hh = f.h / 2
        if (o.fillArgb != 0) fill.color = o.fillArgb
        when (o.kind) {
            ShapeKind.LINE -> canvas.drawLine(-hw, 0f, hw, 0f, stroke)
            ShapeKind.RECT -> {
                if (o.fillArgb != 0) canvas.drawRect(-hw, -hh, hw, hh, fill)
                canvas.drawRect(-hw, -hh, hw, hh, stroke)
            }
            ShapeKind.ELLIPSE -> {
                if (o.fillArgb != 0) canvas.drawOval(-hw, -hh, hw, hh, fill)
                canvas.drawOval(-hw, -hh, hw, hh, stroke)
            }
            ShapeKind.TRIANGLE -> {
                path.rewind(); path.moveTo(0f, -hh); path.lineTo(hw, hh); path.lineTo(-hw, hh); path.close()
                if (o.fillArgb != 0) canvas.drawPath(path, fill)
                canvas.drawPath(path, stroke)
            }
        }
        canvas.restore()
    }
}
