package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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
    /** Sticky note ("Giấy note"): non-zero = a square paper of this colour under the text. */
    val paper: Int = 0,
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t), fontSize = fontSize * t.s)
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = if (paper != 0) paper else argb
    override fun withColor(argb: Int) = if (paper != 0) copy(paper = argb) else copy(argb = argb)

    val isSticky get() = paper != 0

    /**
     * Same box with its height re-measured for the current text and width (a sticky paper never gets shorter than wide).
     * A sticky whose text no longer fits its square first grows wider (up to [STICKY_MAX_W] or the page edge [pageW]),
     * so long notes stay paper-shaped instead of turning into a narrow strip; it never gets narrower than the user made it.
     */
    fun fitted(pageW: Float = Float.MAX_VALUE): TextBox {
        val w = if (isSticky) stickyWidth(pageW) else frame.w
        val h = if (isSticky) max(stickyTextH(w) + 2 * STICKY_PAD, w)
        else max(TextMetrics.height(text, fontSize, bold, w), fontSize * 1.2f)
        val f = if (frame.rot == 0f) {
            val x = if (w > frame.w && frame.x + w > pageW - EDGE) (pageW - EDGE - w).coerceAtLeast(EDGE) else frame.x
            Frame(x, frame.y, w, h)
        } else Frame(frame.cx - w / 2, frame.cy - h / 2, w, h, frame.rot)
        return copy(frame = f)
    }

    private fun stickyTextH(w: Float) = TextMetrics.height(text, fontSize, bold, w - 2 * STICKY_PAD)

    private fun stickyWidth(pageW: Float): Float {
        val cap = minOf(max(STICKY_MAX_W, frame.w), pageW - 2 * EDGE).coerceAtLeast(frame.w)
        var w = frame.w
        while (w < cap && stickyTextH(w) + 2 * STICKY_PAD > w) w = minOf(w + STICKY_STEP, cap)
        return w
    }

    companion object {
        const val MIN_W = 60f
        const val DEFAULT_W = 220f
        const val EDGE = 8f
        const val STICKY_SIDE = 150f
        const val STICKY_PAD = 12f
        const val STICKY_MAX_W = 300f
        private const val STICKY_STEP = 10f

        /** A sticky paper centred on the tap, kept inside the page. */
        fun sticky(id: Long, cx: Float, cy: Float, pageW: Float, text: String, paper: Int, size: Float): TextBox {
            val left = (cx - STICKY_SIDE / 2).coerceIn(EDGE, (pageW - EDGE - STICKY_SIDE).coerceAtLeast(EDGE))
            return TextBox(id, Frame(left, (cy - STICKY_SIDE / 2).coerceAtLeast(EDGE), STICKY_SIDE, STICKY_SIDE), text,
                0xFF1E2433.toInt(), size, false, paper = paper).fitted(pageW)
        }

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
    private val paperFillLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val paperFill: Paint get() = paperFillLocal.get()
    private val paperEdgeLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f } }
    private val paperEdge: Paint get() = paperEdgeLocal.get()
    private val rectLocal = PerThread { RectF() }
    private val rect: RectF get() = rectLocal.get()

    override fun draw(canvas: Canvas, o: TextBox, ctx: ObjectContext) {
        if (o.text.isEmpty() && !o.isSticky) return
        val pad = if (o.isSticky) TextBox.STICKY_PAD else 0f
        canvas.save()
        canvas.translate(o.frame.cx, o.frame.cy)
        canvas.rotate(Math.toDegrees(o.frame.rot.toDouble()).toFloat())
        canvas.translate(-o.frame.w / 2, -o.frame.h / 2)
        if (o.isSticky) {
            rect.set(0f, 0f, o.frame.w, o.frame.h)
            paperFill.color = o.paper
            paperEdge.color = (o.paper and 0x00FFFFFF) or 0x33000000
            canvas.drawRoundRect(rect, STICKY_R, STICKY_R, paperFill)
            canvas.drawRoundRect(rect, STICKY_R, STICKY_R, paperEdge)
        }
        if (o.text.isNotEmpty()) {
            val l = TextMetrics.layout(o.text, o.fontSize, o.bold, o.frame.w - 2 * pad)
            l.paint.color = if (o.isSticky) MindNodeType.onColor(o.paper) else o.argb
            canvas.translate(pad, pad)
            l.draw(canvas)
        }
        canvas.restore()
    }

    private const val STICKY_R = 6f
}
