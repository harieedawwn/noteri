package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

/**
 * "Thêm trang giấy khác": the paper of this one page, instead of the document's. It travels with the page (insert, delete,
 * undo, backup) because it is one of its objects, but nothing can touch it: `PageRenderer` prints it as the page itself.
 * At most one per page.
 */
@Serializable
@SerialName("paper")
data class PagePaper(
    override val id: Long, val style: PaperStyle, val size: PaperSize = PaperSize.A4, val color: Int = 0, val density: PaperDensity = PaperDensity.NORMAL,
    override val locked: Boolean = true, override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    @Transient val paper: Paper = Paper(style, size, color, density)

    override val ofPage get() = true
    override fun bounds(out: FloatArray) = out.fill(0f, 0, 4)
    override fun hit(x: Float, y: Float, pad: Float) = false
    override fun samples(out: FloatArray) = out.fill(FAR, 0, minOf(out.size, 10))
    override fun transformed(t: SelTransform) = this
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = this
    override fun withMeta(meta: ObjMeta) = this

    companion object {
        internal const val FAR = -1e6f
        fun of(id: Long, p: Paper) = PagePaper(id, p.style, p.size, p.colorIndex, p.density)

        /** The paper a page brings itself, or null. Called while drawing: allocates nothing. */
        fun own(objects: List<PageObject>): Paper? {
            for (i in objects.indices) { val o = objects[i]; if (o is PagePaper) return o.paper }
            return null
        }
    }
}

object PagePaperType : ObjectType<PagePaper> {
    override val id = "paper"
    override fun draw(canvas: Canvas, o: PagePaper, ctx: ObjectContext) = Unit
}
