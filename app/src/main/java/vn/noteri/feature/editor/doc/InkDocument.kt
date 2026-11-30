package vn.noteri.feature.editor.doc

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk

/**
 * The open notebook in memory: one mutable stroke list per page, touched only on the main thread.
 * [version] of a page bumps on every change so render caches know when to re-record; [dirty] / [erased]
 * tell autosave what to write.
 */
class InkDocument(initial: List<PageInk>) {
    private val pages: MutableList<MutableList<InkStroke>> =
        initial.map { it.strokes.toMutableList() }.ifEmpty { listOf(mutableListOf()) }.toMutableList()
    private val versions = MutableList(pages.size) { 0 }
    private var nextId: Long = (pages.flatten().maxOfOrNull { it.id } ?: 0L) + 1

    val dirty = HashSet<Int>()
    val erased = HashSet<Int>()
    /** Bumps on any structural change (page added/removed); listeners re-layout. */
    var structureVersion = 0; private set
    var changeCount = 0L; private set

    val pageCount get() = pages.size
    fun strokes(page: Int): List<InkStroke> = pages[page]
    fun version(page: Int) = versions[page]
    fun snapshot(page: Int) = PageInk(pages[page].toList())
    fun strokeCount() = pages.sumOf { it.size }

    fun newId() = nextId++

    fun add(page: Int, strokes: List<InkStroke>) {
        pages[page].addAll(strokes); touch(page)
    }

    /** Removes strokes by id, returning them with their original indices (for undo). */
    fun remove(page: Int, ids: Set<Long>): List<Pair<Int, InkStroke>> {
        val list = pages[page]
        val removed = ArrayList<Pair<Int, InkStroke>>()
        for (i in list.indices) if (list[i].id in ids) removed += i to list[i]
        if (removed.isEmpty()) return removed
        list.removeAll { it.id in ids }
        if (list.isEmpty()) erased += page
        touch(page)
        return removed
    }

    fun restore(page: Int, removed: List<Pair<Int, InkStroke>>) {
        val list = pages[page]
        for ((i, s) in removed.sortedBy { it.first }) list.add(i.coerceAtMost(list.size), s)
        touch(page)
    }

    fun replace(page: Int, strokes: List<InkStroke>) {
        pages[page].clear(); pages[page].addAll(strokes)
        if (strokes.isEmpty()) erased += page
        touch(page)
    }

    fun insertPage(index: Int, ink: List<InkStroke> = emptyList()) {
        pages.add(index, ink.toMutableList()); versions.add(index, 0)
        markShifted(index)
    }

    fun deletePage(index: Int): List<InkStroke> {
        val gone = pages.removeAt(index); versions.removeAt(index)
        if (pages.isEmpty()) { pages.add(mutableListOf()); versions.add(0) }
        markShifted(index)
        return gone
    }

    /** Pages from [from] on moved: rewrite them all, empty ones included (a delete command). */
    private fun markShifted(from: Int) {
        for (i in from until pages.size) { dirty += i; erased += i; versions[i]++ }
        structureVersion++; changeCount++
    }

    private fun touch(page: Int) { versions[page]++; dirty += page; changeCount++ }
}
