package vn.noteri.feature.editor.select

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.Crop
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ImageObj
import vn.noteri.feature.editor.objects.MindMapLayout
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.SelTransform

/** Builds the undoable [EditItems] for each selection action. Pure on the document (nothing is applied here). */
object SelectionActions {
    const val DUPLICATE_OFFSET = 18f

    fun mapStroke(s: InkStroke, t: SelTransform): InkStroke {
        val p = s.points.copyOf()
        for (i in 0 until s.count) {
            val x = s.x(i); val y = s.y(i)
            p[i * InkStroke.STRIDE] = t.mapX(x, y); p[i * InkStroke.STRIDE + 1] = t.mapY(x, y)
        }
        return InkStroke(s.id, s.tool, s.argb, (s.size * t.s).coerceAtLeast(0.2f), p, s.stylus)
    }

    /** Moves/scales/rotates the selection; locked objects stay where they are. */
    fun transform(doc: InkDocument, sel: SelectionModel, t: SelTransform): EditItems? {
        if (t.isIdentity) return null
        val s = sel.selectedStrokes(doc).map { Change(it, mapStroke(it, t)) }
        val o = sel.selectedObjects(doc).filter { !it.locked }.map { Change(it, it.transformed(t)) }
        return if (s.isEmpty() && o.isEmpty()) null else EditItems(sel.page, s, o)
    }

    fun delete(doc: InkDocument, sel: SelectionModel): EditItems? {
        val s = sel.selectedStrokes(doc).map { Change(it, null) }
        val o = sel.selectedObjects(doc).filter { !it.locked }.map { Change(it, null) }
        return if (s.isEmpty() && o.isEmpty()) null else EditItems(sel.page, s, o)
    }

    class Duplicate(val edit: EditItems, val strokeIds: Set<Long>, val objectIds: Set<Long>)

    /** Copies of the selection shifted by [DUPLICATE_OFFSET]; they get fresh ids and sit on top. */
    fun duplicate(doc: InkDocument, sel: SelectionModel): Duplicate? {
        val move = SelTransform.move(DUPLICATE_OFFSET, DUPLICATE_OFFSET)
        val newS = sel.selectedStrokes(doc).map { val m = mapStroke(it, move); InkStroke(doc.newId(), m.tool, m.argb, m.size, m.points, m.stylus) }
        val idMap = HashMap<Long, Long>()
        val src = sel.selectedObjects(doc)
        for (o in src) idMap[o.id] = doc.newId()
        val newO = src.map { o ->
            val moved = o.transformed(move).withId(idMap.getValue(o.id))
            // A copied mind-map branch keeps its own links; a lone copied child stays attached to the original parent.
            if (moved is MindNode && idMap.containsKey(moved.parentId)) moved.copy(parentId = idMap.getValue(moved.parentId)) else moved
        }
        if (newS.isEmpty() && newO.isEmpty()) return null
        return Duplicate(EditItems(sel.page, newS.map { Change(null, it) }, newO.map { Change(null, it) }), newS.mapTo(HashSet()) { it.id }, newO.mapTo(HashSet()) { it.id })
    }

    fun recolor(doc: InkDocument, sel: SelectionModel, argb: Int): EditItems? {
        val s = sel.selectedStrokes(doc).map { Change(it, InkStroke(it.id, it.tool, argb, it.size, it.points, it.stylus)) }
        val o = sel.selectedObjects(doc).filter { !it.locked && it.colorArgb != null }.map { Change(it, it.withColor(argb)) }
        return if (s.isEmpty() && o.isEmpty()) null else EditItems(sel.page, s, o)
    }

    fun setLocked(doc: InkDocument, sel: SelectionModel, locked: Boolean): EditItems? {
        val o = sel.selectedObjects(doc).filter { it.locked != locked }.map { Change(it, it.withLocked(locked)) }
        return if (o.isEmpty()) null else EditItems(sel.page, objects = o)
    }

    /** A new node (placed where [layout] puts it) plus the layout moves of its tree, undone together. */
    fun addWithLayout(page: Int, node: PageObject, layout: EditItems?): EditItems {
        val changes = layout?.objectChanges().orEmpty()
        val placed = changes.firstOrNull { it.after?.id == node.id }?.after ?: node
        val moved = changes.filter { it.after?.id != node.id }
        return EditItems(page, objects = listOf(Change<PageObject>(null, placed)) + moved)
    }

    fun replace(page: Int, old: PageObject, new: PageObject) = EditItems(page, objects = listOf(Change(old, new)))
    fun add(page: Int, o: PageObject) = EditItems(page, objects = listOf(Change(null, o)))
    fun addStroke(page: Int, s: InkStroke) = EditItems(page, listOf(Change(null, s)))

    fun flip(doc: InkDocument, sel: SelectionModel, horizontal: Boolean): EditItems? {
        val img = sel.selectedObjects(doc).filterIsInstance<ImageObj>().firstOrNull { !it.locked } ?: return null
        return replace(sel.page, img, if (horizontal) img.flippedH() else img.flippedV())
    }

    fun crop(doc: InkDocument, sel: SelectionModel, crop: Crop): EditItems? {
        val img = sel.selectedObjects(doc).filterIsInstance<ImageObj>().firstOrNull { !it.locked } ?: return null
        val next = img.cropped(crop)
        return if (next == img) null else replace(sel.page, img, next)
    }

    /** "Sắp xếp tự động" for the mind map(s) containing the selected nodes (or every node on the page). */
    fun autoLayout(doc: InkDocument, page: Int, nodes: List<MindNode>): EditItems? {
        if (nodes.isEmpty()) return null
        val items = nodes.map { MindMapLayout.Item(it.id, it.parentId, it.frame.x, it.frame.y, it.frame.w, it.frame.h) }
        val pos = MindMapLayout.layout(items)
        val changes = nodes.mapNotNull { n ->
            val p = pos[n.id] ?: return@mapNotNull null
            if (p.x == n.frame.x && p.y == n.frame.y) null else Change<PageObject>(n, n.copy(frame = Frame(p.x, p.y, n.frame.w, n.frame.h, n.frame.rot)))
        }
        return if (changes.isEmpty()) null else EditItems(page, objects = changes)
    }

    /** The whole mind map(s) the selected nodes belong to (their roots and every descendant). */
    fun mindMapOf(doc: InkDocument, page: Int, selected: Collection<PageObject>): List<MindNode> {
        val all = doc.objects(page).filterIsInstance<MindNode>()
        if (all.isEmpty()) return emptyList()
        val byId = all.associateBy { it.id }
        fun rootOf(n: MindNode): Long { var c = n; var guard = 0; while (c.parentId != 0L && guard++ < 1000) c = byId[c.parentId] ?: break; return c.id }
        val roots = selected.filterIsInstance<MindNode>().mapTo(HashSet()) { rootOf(it) }
        if (roots.isEmpty()) return emptyList()
        return all.filter { rootOf(it) in roots }
    }
}
