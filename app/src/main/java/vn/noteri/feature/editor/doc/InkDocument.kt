package vn.noteri.feature.editor.doc

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.feature.pdf.PageGeom

/**
 * The open notebook in memory: one mutable stroke list per page, touched only on the main thread.
 * [version] of a page bumps on every change so render caches know when to re-record; [dirty] / [erased]
 * tell autosave what to write.
 */
class InkDocument(initial: List<PageInk>, pdfPages: List<PageGeom>? = null) {
    /** PDF documents: size and background of every page, parallel to the ink pages. Null for notebooks. */
    val geom: MutableList<PageGeom>? = pdfPages?.toMutableList()
    /** Geometry of the page [deletePage] removed last, so undo can put it back. */
    var removedGeom: PageGeom? = null; private set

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

    /** [g] is the geometry for PDF documents; a blank page defaults to the size of the page before it. */
    fun insertPage(index: Int, ink: List<InkStroke> = emptyList(), g: PageGeom? = null) {
        pages.add(index, ink.toMutableList()); versions.add(index, 0)
        geom?.let { it.add(index, g ?: it.getOrNull(index - 1)?.copy(src = -1) ?: PageGeom(595f, 842f, -1)) }
        markShifted(index)
    }

    /** Heights of every page laid out [width] wide (PDF pages differ in size); null when all pages are alike. */
    fun worldHeights(width: Float): FloatArray? = geom?.let { g -> FloatArray(g.size) { g[it].worldHeight(width) } }

    fun deletePage(index: Int): List<InkStroke> {
        val gone = pages.removeAt(index); versions.removeAt(index)
        removedGeom = geom?.removeAt(index)
        if (pages.isEmpty()) {
            pages.add(mutableListOf()); versions.add(0)
            geom?.add(removedGeom?.copy(src = -1) ?: PageGeom(595f, 842f, -1))
        }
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
