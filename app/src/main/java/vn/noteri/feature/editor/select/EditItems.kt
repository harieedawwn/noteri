package vn.noteri.feature.editor.select

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.undo.Command

/** One item's change: before == null adds [after]; after == null removes [before]; both replace (same id). */
class Change<T>(val before: T?, val after: T?)

/**
 * Every selection action (move, scale, rotate, recolour, duplicate, delete, lock, flip, crop, text edit, auto
 * layout…) is one [EditItems]: a list of stroke and object changes on one page, undone as a single step.
 */
class EditItems(
    override val page: Int,
    private val strokes: List<Change<InkStroke>> = emptyList(),
    private val objects: List<Change<PageObject>> = emptyList(),
) : Command {
    private var strokeIdx = IntArray(0)
    private var objectIdx = IntArray(0)

    fun objectChanges(): List<Change<PageObject>> = objects

    /** A copy of [list] with the object changes made. */
    fun appliedTo(list: List<PageObject>): List<PageObject> = list.toMutableList().also { forward(it, objects) { o -> o.id } }

    val isEmpty get() = strokes.isEmpty() && objects.isEmpty()

    override fun redo(doc: InkDocument) = doc.edit(page) { s, o ->
        strokeIdx = forward(s, strokes) { it.id }
        objectIdx = forward(o, objects) { it.id }
    }

    override fun undo(doc: InkDocument) = doc.edit(page) { s, o ->
        backward(s, strokes, strokeIdx) { it.id }
        backward(o, objects, objectIdx) { it.id }
    }

    private fun <T> forward(list: MutableList<T>, changes: List<Change<T>>, id: (T) -> Long): IntArray {
        val idx = IntArray(changes.size) { -1 }
        for ((n, c) in changes.withIndex()) {
            val b = c.before; val a = c.after
            when {
                b == null && a != null -> { list.add(a); idx[n] = list.size - 1 }
                a == null && b != null -> { val i = list.indexOfFirst { id(it) == id(b) }; if (i >= 0) { list.removeAt(i); idx[n] = i } }
                a != null && b != null -> { val i = list.indexOfFirst { id(it) == id(b) }; if (i >= 0) { list[i] = a; idx[n] = i } }
            }
        }
        return idx
    }

    private fun <T> backward(list: MutableList<T>, changes: List<Change<T>>, idx: IntArray, id: (T) -> Long) {
        for (n in changes.indices.reversed()) {
            val c = changes[n]; val b = c.before; val a = c.after
            when {
                b == null && a != null -> { val i = list.indexOfLast { id(it) == id(a) }; if (i >= 0) list.removeAt(i) }
                a == null && b != null -> if (idx[n] >= 0) list.add(idx[n].coerceAtMost(list.size), b)
                a != null && b != null -> { val i = list.indexOfFirst { id(it) == id(a) }; if (i >= 0) list[i] = b }
            }
        }
    }
}
