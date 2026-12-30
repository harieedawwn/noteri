package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.select.SelTransform

/**
 * "Đánh dấu trang": a ribbon hanging from the top of the page, and the page's line in the contents ([title], may be empty).
 * It is an object of the page, so it moves, undoes, backs up and disappears with it. At most one per page; never touched
 * by the lasso, the eraser or a tap: only the contents sheet and the ⋯ menu change it.
 */
@Serializable
@SerialName("mark")
data class PageMark(
    override val id: Long, val title: String = "",
    override val locked: Boolean = true, override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) { out[0] = X; out[1] = 0f; out[2] = X + W; out[3] = H }
    override fun hit(x: Float, y: Float, pad: Float) = false
    override fun samples(out: FloatArray) = out.fill(FAR, 0, minOf(out.size, 10))
    override fun transformed(t: SelTransform) = this
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = this
    override fun withMeta(meta: ObjMeta) = this

    companion object {
        const val W = 17f
        const val H = 30f
        const val X = PageLayout.PAGE_W - 44f
        const val NOTCH = 7f
        private const val FAR = -1e6f
    }
}

object PageMarkType : ObjectType<PageMark> {
    override val id = "mark"
    override val overInk get() = false
    private val paint = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RIBBON } }
    private val shape = PerThread {
        Path().apply {
            moveTo(PageMark.X, 0f); lineTo(PageMark.X + PageMark.W, 0f); lineTo(PageMark.X + PageMark.W, PageMark.H)
            lineTo(PageMark.X + PageMark.W / 2, PageMark.H - PageMark.NOTCH); lineTo(PageMark.X, PageMark.H); close()
        }
    }
    override fun draw(canvas: Canvas, o: PageMark, ctx: ObjectContext) = canvas.drawPath(shape.get(), paint.get())
    private const val RIBBON = 0xFFC8402F.toInt()
}
