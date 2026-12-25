package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * "Băng che": an opaque paper strip over ink, objects and PDF. A tap lifts it (see [TapeState]); whether it is lifted
 * is never saved, so a reopened page is covered again.
 */
@Serializable
@SerialName("tape")
data class TapeObj(
    override val id: Long,
    val frame: Frame,
    val argb: Int,
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t))
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copy(argb = argb or OPAQUE)

    private companion object { const val OPAQUE = 0xFF000000.toInt() }
}

object TapeType : ObjectType<TapeObj> {
    override val id = "tape"
    override val overInk get() = true

    private val fillLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val edgeLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = EDGE } }
    private val dashLocal = PerThread {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = OPEN_EDGE; pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f) }
    }

    override fun draw(canvas: Canvas, o: TapeObj, ctx: ObjectContext) {
        val fill = fillLocal.get(); val edge = edgeLocal.get()
        fill.color = o.argb; edge.color = darker(o.argb)
        strip(canvas, o.frame, fill)
        strip(canvas, o.frame, edge)
    }

    override fun drawOpen(canvas: Canvas, o: TapeObj, ctx: ObjectContext) {
        val dash = dashLocal.get()
        dash.color = darker(o.argb)
        strip(canvas, o.frame, dash)
    }

    private fun strip(canvas: Canvas, f: Frame, p: Paint) {
        canvas.save()
        if (f.rot != 0f) canvas.rotate(Math.toDegrees(f.rot.toDouble()).toFloat(), f.cx, f.cy)
        canvas.drawRoundRect(f.x, f.y, f.x + f.w, f.y + f.h, RADIUS, RADIUS, p)
        canvas.restore()
    }

    private fun darker(argb: Int): Int {
        fun part(shift: Int) = ((argb shr shift and 0xFF) * EDGE_SHADE).toInt() shl shift
        return OPAQUE or part(16) or part(8) or part(0)
    }

    private const val OPAQUE = 0xFF000000.toInt()
    private const val EDGE_SHADE = 0.72f
    private const val EDGE = 0.8f
    private const val OPEN_EDGE = 1.4f
    private const val RADIUS = 2.5f
}

/** Which strips are lifted right now. Lives as long as the editor is open and is never written anywhere. Main thread only. */
class TapeState {
    private val open = HashSet<Long>()
    /** The surface redraws on it. */
    var onChange: () -> Unit = {}

    val lifted: Set<Long> get() = open
    fun toggle(id: Long) { if (!open.remove(id)) open += id; onChange() }
    fun coverAll() { open.clear(); onChange() }
    fun openAll(ids: Collection<Long>) { open += ids; onChange() }

    companion object {
        /** The strip a tap at ([x],[y]) means: the top one under the point, else one within [pad]. */
        fun at(objects: List<PageObject>, x: Float, y: Float, pad: Float): TapeObj? =
            (objects.lastOrNull { it is TapeObj && it.hit(x, y, 0f) } ?: objects.lastOrNull { it is TapeObj && it.hit(x, y, pad) }) as TapeObj?
    }
}
