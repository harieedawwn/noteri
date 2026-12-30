package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import vn.noteri.core.design.paper.AnswerLayout
import vn.noteri.core.design.paper.AnswerLayouts
import vn.noteri.core.design.paper.Bubble
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.select.Change
import vn.noteri.feature.editor.select.EditItems

/**
 * What is filled in on the answer sheet of this page: group key → chosen value (see [AnswerLayout]). One per page, made by
 * the first tick and gone with the last. Part of the page like [PagePaper]: `PageRenderer` draws it right on the paper,
 * and only while the page really is a sheet of [style].
 */
@Serializable
@SerialName("answers")
data class Answers(
    override val id: Long, val style: PaperStyle, val marks: Map<String, Int> = emptyMap(),
    override val locked: Boolean = true, override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    @Transient val layout: AnswerLayout? = AnswerLayouts.of(style)
    /** Chosen value per group of [layout], -1 = none. */
    @Transient val values: IntArray = layout?.groups?.let { g -> IntArray(g.size) { marks[g[it].key] ?: -1 } } ?: IntArray(0)
    /** "12/18" for each part. */
    @Transient val tally: List<String> = layout?.let { l -> l.parts.map { "${l.answered(it.part, values)}/${it.questions}" } }.orEmpty()

    override val ofPage get() = true
    override fun bounds(out: FloatArray) = out.fill(0f, 0, 4)
    override fun hit(x: Float, y: Float, pad: Float) = false
    override fun samples(out: FloatArray) = out.fill(PagePaper.FAR, 0, minOf(out.size, 10))
    override fun transformed(t: SelTransform) = this
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = this
    override fun withMeta(meta: ObjMeta) = this

    companion object {
        fun on(objects: List<PageObject>): Answers? {
            for (i in objects.indices) { val o = objects[i]; if (o is Answers) return o }
            return null
        }

        /** The undoable edit for touching [b] on [page]; null when it changes nothing. */
        fun edit(doc: InkDocument, page: Int, style: PaperStyle, b: Bubble, keep: Boolean = false): EditItems? {
            val layout = AnswerLayouts.of(style) ?: return null
            val old = on(doc.objects(page))
            // Marks of another format mean nothing on this sheet: they are replaced.
            val before = old?.takeIf { it.style == style }?.marks.orEmpty()
            val marks = layout.choose(before, b, keep)
            if (marks == before) return null
            val next = if (marks.isEmpty()) null else old?.copy(style = style, marks = marks) ?: Answers(doc.newId(), style, marks)
            return EditItems(page, objects = listOf(Change<PageObject>(old, next)))
        }
    }
}

object AnswersType : ObjectType<Answers> {
    override val id = "answers"
    override fun draw(canvas: Canvas, o: Answers, ctx: ObjectContext) = Unit
}
