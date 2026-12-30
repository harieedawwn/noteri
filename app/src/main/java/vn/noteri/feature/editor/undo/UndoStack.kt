package vn.noteri.feature.editor.undo

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.pdf.PageGeom

/**
 * One undoable edit. Each command knows its page so undo can scroll there. Commands are applied with [redo]
 * when first pushed. P07 adds Transform / AddObject / EditObject / DeleteObject as more implementations.
 */
interface Command {
    val page: Int
    fun redo(doc: InkDocument)
    fun undo(doc: InkDocument)
}

class AddStrokes(override val page: Int, private val strokes: List<InkStroke>) : Command {
    override fun redo(doc: InkDocument) = doc.add(page, strokes)
    override fun undo(doc: InkDocument) { doc.remove(page, strokes.mapTo(HashSet()) { it.id }) }
}

/**
 * Strokes removed by one eraser gesture. The eraser removes live in several batches (each with indices valid at
 * its time), so undo restores the batches in reverse order. Recorded with [UndoStack.record] (already applied).
 */
class EraseStrokes(override val page: Int, batches: List<List<Pair<Int, InkStroke>>>) : Command {
    private var batches = batches
    override fun redo(doc: InkDocument) {
        batches = listOf(doc.remove(page, batches.flatten().mapTo(HashSet()) { it.second.id }))
    }
    override fun undo(doc: InkDocument) { for (b in batches.asReversed()) doc.restore(page, b) }
}

/** A new page; [geom] and [objects] for one that brings its own paper. */
class AddPage(override val page: Int, private val geom: PageGeom? = null, private val objects: List<vn.noteri.feature.editor.objects.PageObject> = emptyList()) : Command {
    override fun redo(doc: InkDocument) = doc.insertPage(page, g = geom, objects = objects)
    override fun undo(doc: InkDocument) { doc.deletePage(page) }
}

class DeletePage(override val page: Int) : Command {
    private var ink: List<InkStroke> = emptyList()
    private var geom: PageGeom? = null
    private var objects: List<vn.noteri.feature.editor.objects.PageObject> = emptyList()
    private var ready = false
    override fun redo(doc: InkDocument) { ink = doc.deletePage(page); geom = doc.removedGeom; objects = doc.lastDeletedObjects; ready = doc.removedReady }
    override fun undo(doc: InkDocument) = doc.insertPage(page, ink, geom, objects, ready)
}

/** Linear history, at most [max] steps; pushing after undo drops the redo branch. */
class UndoStack(private val doc: InkDocument, private val max: Int = MAX_STEPS) {
    private val done = ArrayDeque<Command>()
    private val undone = ArrayDeque<Command>()

    val canUndo get() = done.isNotEmpty()
    val canRedo get() = undone.isNotEmpty()
    val size get() = done.size

    /** Applies [c] and records it. */
    fun push(c: Command) {
        c.redo(doc)
        done.addLast(c)
        if (done.size > max) done.removeFirst()
        undone.clear()
    }

    /** Records [c] that the caller already applied (live eraser). */
    fun record(c: Command) {
        done.addLast(c)
        if (done.size > max) done.removeFirst()
        undone.clear()
    }

    /** Returns the page the change was on, or null if there was nothing to undo. */
    fun undo(): Int? {
        val c = done.removeLastOrNull() ?: return null
        c.undo(doc); undone.addLast(c)
        return c.page
    }

    fun redo(): Int? {
        val c = undone.removeLastOrNull() ?: return null
        c.redo(doc); done.addLast(c)
        return c.page
    }

    companion object { const val MAX_STEPS = 200 }
}
