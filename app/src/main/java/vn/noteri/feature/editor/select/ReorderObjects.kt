package vn.noteri.feature.editor.select

import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.undo.Command

/**
 * "Lên trên / Xuống dưới": moves the objects [ids] to the top or bottom of the page's stacking order, keeping their
 * relative order. Undo restores the exact previous order.
 */
class ReorderObjects(override val page: Int, private val ids: Set<Long>, private val toFront: Boolean) : Command {
    private var before: List<Long> = emptyList()

    override fun redo(doc: InkDocument) = doc.edit(page) { _, o ->
        before = o.map { it.id }
        val moving = o.filter { it.id in ids }
        val rest = o.filter { it.id !in ids }
        o.clear(); o.addAll(if (toFront) rest + moving else moving + rest)
    }

    override fun undo(doc: InkDocument) = doc.edit(page) { _, o ->
        val byId = o.associateBy { it.id }
        val restored = before.mapNotNull { byId[it] }
        // Objects added later (cannot happen mid-undo, kept for safety) stay on top.
        val extra = o.filter { it.id !in before }
        o.clear(); o.addAll(restored + extra)
    }

    companion object {
        /** Null when nothing would change (already there). */
        fun of(doc: InkDocument, sel: SelectionModel, toFront: Boolean): ReorderObjects? {
            if (sel.objects.isEmpty()) return null
            val order = doc.objects(sel.page).map { it.id }
            val moved = order.filter { it in sel.objects }
            val rest = order.filter { it !in sel.objects }
            val next = if (toFront) rest + moved else moved + rest
            return if (next == order) null else ReorderObjects(sel.page, sel.objects, toFront)
        }
    }
}
