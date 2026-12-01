package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.max

/** A text box. [frame].h follows the wrapped text (see [fitted]); the tap point is the top-left corner. */
@Serializable
@SerialName("text")
data class TextBox(
    override val id: Long,
    val frame: Frame,
    val text: String,
    val argb: Int,
    val fontSize: Float = 18f,
    val bold: Boolean = false,
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t), fontSize = fontSize * t.s)
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copy(argb = argb)

    /** Same box with its height re-measured for the current text and width. */
    fun fitted(): TextBox {
        val h = max(TextMetrics.height(text, fontSize, bold, frame.w), fontSize * 1.2f)
        val f = if (frame.rot == 0f) Frame(frame.x, frame.y, frame.w, h) else Frame(frame.cx - frame.w / 2, frame.cy - h / 2, frame.w, h, frame.rot)
        return copy(frame = f)
    }

    companion object {
        const val MIN_W = 60f
        const val DEFAULT_W = 220f
        const val EDGE = 8f

        /**
         * New box with its top-left exactly at the tap ([x],[y]); only shifted left if the page edge would leave it
         * narrower than [MIN_W].
         */
        fun placed(id: Long, x: Float, y: Float, pageW: Float, text: String, argb: Int, size: Float, bold: Boolean): TextBox {
            val w = minOf(DEFAULT_W, pageW - x - EDGE).coerceAtLeast(MIN_W)
            val left = if (x + w > pageW - EDGE + 0.5f) (pageW - EDGE - w).coerceAtLeast(0f) else x
            return TextBox(id, Frame(left, y, w, size * 1.2f), text, argb, size, bold).fitted()
        }
    }
}

object TextType : ObjectType<TextBox> {
    override val id = "text"
    override fun draw(canvas: Canvas, o: TextBox, ctx: ObjectContext) {
        if (o.text.isEmpty()) return
        val l = TextMetrics.layout(o.text, o.fontSize, o.bold, o.frame.w)
        l.paint.color = o.argb
        canvas.save()
        canvas.translate(o.frame.cx, o.frame.cy)
        canvas.rotate(Math.toDegrees(o.frame.rot.toDouble()).toFloat())
        canvas.translate(-o.frame.w / 2, -o.frame.h / 2)
        l.draw(canvas)
        canvas.restore()
    }
}
