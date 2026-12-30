package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** "Liên kết": a small label on the page that opens another note ([docId]) with one tap. [title] is what it said when it was made. */
@Serializable
@SerialName("link")
data class LinkObj(
    override val id: Long, val frame: Frame, val docId: String, val title: String, val argb: Int = BLUE,
    override val locked: Boolean = false, override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t))
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copy(argb = argb)

    companion object {
        const val H = 30f
        const val BLUE = 0xFF2F5FB8.toInt()
        private const val MAX_W = 260f
        private const val ICON_W = 31f
        private const val PAD_END = 12f

        fun create(id: Long, cx: Float, cy: Float, docId: String, title: String): LinkObj {
            val w = (ICON_W + LinkType.measure(title) + PAD_END).coerceIn(56f, MAX_W)
            return LinkObj(id, Frame(cx - w / 2, cy - H / 2, w, H), docId, title)
        }
    }
}

object LinkType : ObjectType<LinkObj> {
    override val id = "link"
    private val fill = PerThread { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val ring = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.1f; strokeCap = Paint.Cap.ROUND } }
    private val text = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = SIZE; isFakeBoldText = true } }
    private val rect = PerThread { RectF() }

    fun measure(s: String): Float = text.get().measureText(s)

    override fun draw(canvas: Canvas, o: LinkObj, ctx: ObjectContext) {
        val f = o.frame; val r = rect.get(); val p = fill.get(); val line = ring.get(); val t = text.get()
        val k = f.h / LinkObj.H
        canvas.save()
        if (f.rot != 0f) canvas.rotate(Math.toDegrees(f.rot.toDouble()).toFloat(), f.cx, f.cy)
        canvas.translate(f.x, f.y); canvas.scale(k, k)
        val w = f.w / k
        r.set(0f, 0f, w, LinkObj.H)
        p.color = o.argb and 0x00FFFFFF or TINT
        canvas.drawRoundRect(r, RADIUS, RADIUS, p)
        line.color = o.argb; t.color = o.argb
        // Two chain links, leaning.
        canvas.save(); canvas.rotate(-45f, 17f, 15f)
        r.set(8.4f, 11.8f, 17.7f, 18.2f); canvas.drawRoundRect(r, 3.2f, 3.2f, line)
        r.set(16.3f, 11.8f, 25.6f, 18.2f); canvas.drawRoundRect(r, 3.2f, 3.2f, line)
        canvas.restore()
        canvas.clipRect(0f, 0f, w - 7f, LinkObj.H)
        canvas.drawText(o.title, 31f, 19.7f, t)
        canvas.restore()
    }

    private const val SIZE = 13.5f
    private const val RADIUS = 9f
    private const val TINT = 0x29000000
}
