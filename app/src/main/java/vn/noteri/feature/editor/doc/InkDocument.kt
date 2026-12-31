package vn.noteri.feature.editor.doc

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.feature.pdf.PageGeom
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.PagePaper

/**
 * The open notebook in memory: one mutable stroke list per page, touched only on the main thread.
 * [version] of a page bumps on every change so render caches know when to re-record; [dirty] / [erased]
 * tell autosave what to write.
 */
class InkDocument(initial: List<PageInk>, pdfPages: List<PageGeom>? = null, initialObjects: List<List<PageObject>> = emptyList()) {
    /** PDF documents: size and background of every page, parallel to the ink pages. Null for notebooks. */
    val geom: MutableList<PageGeom>? = pdfPages?.toMutableList()
    /** Geometry of the page [deletePage] removed last, so undo can put it back. */
    var removedGeom: PageGeom? = null; private set

    private val pages: MutableList<MutableList<InkStroke>> =
        initial.map { it.strokes.toMutableList() }.ifEmpty { listOf(mutableListOf()) }.toMutableList()
    private val objs: MutableList<MutableList<PageObject>> =
        MutableList(pages.size) { i -> initialObjects.getOrNull(i)?.toMutableList() ?: mutableListOf() }
    private val versions = MutableList(pages.size) { 0 }
    /** Pages put at the end by [appendNext], see [PageFlow]. */
    private val auto = MutableList(pages.size) { false }
    private var nextId: Long = maxOf(pages.flatten().maxOfOrNull { it.id } ?: 0L, objs.flatten().maxOfOrNull { it.id } ?: 0L) + 1

    /** Items being dragged by the selection: hidden from page rendering while the overlay draws them. */
    private var held: Set<Long> = emptySet()
    private var heldPage = -1
    private var renderCache: Triple<Int, Int, List<InkStroke>>? = null   // page, version, strokes without held
    private var renderObjCache: Triple<Int, Int, List<PageObject>>? = null

    val dirty = HashSet<Int>()
    val erased = HashSet<Int>()
    /** Bumps on any structural change (page added/removed); listeners re-layout. */
    var structureVersion = 0; private set
    /** Bumps when pages move to another index; unchanged while [structureVersion] grows = a page was only added below the others. */
    var shiftVersion = 0; private set
    var changeCount = 0L; private set

    val pageCount get() = pages.size
    /** Pages that belong to the note, without the blank ones [appendNext] keeps ready at the end. */
    val keptCount get() = PageFlow.kept(pages.size) { auto[it] && pages[it].isEmpty() && objs[it].isEmpty() }
    fun strokes(page: Int): List<InkStroke> = pages[page]
    fun version(page: Int) = versions[page]
    fun snapshot(page: Int) = PageInk(pages[page].toList())
    fun strokeCount() = pages.sumOf { it.size }

    /** Objects of [page] in stacking order (last = on top). */
    fun objects(page: Int): List<PageObject> = objs[page]

    /** Strokes to draw on [page]: all of them minus the ones the selection is holding. */
    fun renderStrokes(page: Int): List<InkStroke> {
        if (page != heldPage || held.isEmpty()) return pages[page]
        renderCache?.let { if (it.first == page && it.second == versions[page]) return it.third }
        return pages[page].filter { it.id !in held }.also { renderCache = Triple(page, versions[page], it) }
    }

    fun renderObjects(page: Int): List<PageObject> {
        if (page != heldPage || held.isEmpty()) return objs[page]
        renderObjCache?.let { if (it.first == page && it.second == versions[page]) return it.third }
        return objs[page].filter { it.id !in held }.also { renderObjCache = Triple(page, versions[page], it) }
    }

    /** Hides [ids] of [page] from rendering (null/empty = show again). Bumps the page version so caches follow. */
    fun hold(page: Int, ids: Set<Long>) {
        val old = heldPage
        held = ids; heldPage = if (ids.isEmpty()) -1 else page
        renderCache = null; renderObjCache = null
        if (old >= 0 && old < versions.size) versions[old]++
        if (page in versions.indices) versions[page]++
    }

    /**
     * Runs [change] on the page's mutable lists (strokes, objects) as one edit: bumps the version, marks the page
     * dirty and remembers that an emptied ink page was erased on purpose.
     */
    fun edit(page: Int, change: (MutableList<InkStroke>, MutableList<PageObject>) -> Unit) {
        val before = pages[page].size
        change(pages[page], objs[page])
        if (before > 0 && pages[page].isEmpty()) erased += page
        touch(page)
    }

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
    fun insertPage(index: Int, ink: List<InkStroke> = emptyList(), g: PageGeom? = null, objects: List<PageObject> = emptyList(), ready: Boolean = false) {
        pages.add(index, ink.toMutableList()); objs.add(index, objects.toMutableList()); versions.add(index, 0); auto.add(index, ready)
        geom?.let { it.add(index, g ?: it.getOrNull(index - 1)?.copy(src = -1) ?: PageGeom(595f, 842f, -1)) }
        markShifted(index)
    }

    /** The paper page [page] brings itself ("Thêm trang giấy khác"), or null. */
    fun ownPaper(page: Int): Paper? = PagePaper.own(objs[page])

    /**
     * Puts a blank page below the last one. Not an edit: nothing is dirty and undo does not know it. Pages at the end never move the
     * index of another page, so every recorded step stays valid.
     */
    fun appendNext() {
        pages.add(mutableListOf()); objs.add(mutableListOf()); versions.add(0); auto.add(true)
        structureVersion++
    }

    /** Lowest point of the ink and objects on [page]; 0 when it is empty. */
    fun contentBottom(page: Int): Float {
        var b = 0f
        for (s in pages[page]) b = maxOf(b, s.bounds[3])
        if (objs[page].isNotEmpty()) { val q = FloatArray(4); for (o in objs[page]) { o.bounds(q); b = maxOf(b, q[3]) } }
        return b
    }

    /**
     * Heights of every page laid out [width] wide; null when all pages are alike. PDF pages differ in size; in a notebook
     * only pages with their own paper do, and 0 stands for the others.
     */
    fun worldHeights(width: Float): FloatArray? = geom?.let { g -> FloatArray(g.size) { g[it].worldHeight(width) } }
        ?: if (objs.none { PagePaper.own(it) != null }) null else FloatArray(objs.size) { i -> ownPaper(i)?.let { width / it.aspect } ?: 0f }

    /** Removes the page; its objects are kept in [lastDeletedObjects] for the undo command. */
    fun deletePage(index: Int): List<InkStroke> {
        val gone = pages.removeAt(index); versions.removeAt(index)
        lastDeletedObjects = objs.removeAt(index)
        removedReady = auto.removeAt(index)
        removedGeom = geom?.removeAt(index)
        if (pages.isEmpty()) {
            pages.add(mutableListOf()); objs.add(mutableListOf()); versions.add(0); auto.add(false)
            geom?.add(removedGeom?.copy(src = -1) ?: PageGeom(595f, 842f, -1))
        }
        markShifted(index)
        return gone
    }

    var lastDeletedObjects: List<PageObject> = emptyList(); private set
    /** The page [deletePage] removed last was one of [appendNext]'s. */
    var removedReady = false; private set

    /** Pages from [from] on moved: rewrite them all, empty ones included (a delete command). */
    private fun markShifted(from: Int) {
        for (i in from until pages.size) { dirty += i; erased += i; versions[i]++ }
        structureVersion++; shiftVersion++; changeCount++
    }

    /** Text is being typed on [page]: nothing changed yet, but the page has to be written. */
    fun draft(page: Int) { if (page in pages.indices) { dirty += page; changeCount++ } }

    private fun touch(page: Int) { versions[page]++; dirty += page; changeCount++ }
}
