package vn.noteri.feature.editor.select

import androidx.compose.runtime.Immutable
import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.objects.ImageObj
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.doc.InkDocument

/** What is selected on one page. Lives in the ViewModel and is shared with the surface; main thread only. */
class SelectionModel {
    var page = -1; private set
    var strokes: Set<Long> = emptySet(); private set
    var objects: Set<Long> = emptySet(); private set
    /** Bumps on every change; the surface and the action bar follow it. */
    var version = 0; private set

    val isEmpty get() = strokes.isEmpty() && objects.isEmpty()

    fun set(page: Int, strokes: Set<Long>, objects: Set<Long>) {
        this.page = page; this.strokes = strokes; this.objects = objects; version++
    }

    fun clear() { if (!isEmpty) { strokes = emptySet(); objects = emptySet(); page = -1; version++ } }

    fun selectedStrokes(doc: InkDocument): List<InkStroke> =
        if (page < 0 || page >= doc.pageCount) emptyList() else doc.strokes(page).filter { it.id in strokes }

    fun selectedObjects(doc: InkDocument): List<PageObject> =
        if (page < 0 || page >= doc.pageCount) emptyList() else doc.objects(page).filter { it.id in objects }

    /** Drops ids that no longer exist (after undo/redo); clears when nothing is left. */
    fun prune(doc: InkDocument) {
        if (isEmpty) return
        if (page >= doc.pageCount) { clear(); return }
        val sIds = doc.strokes(page).mapTo(HashSet()) { it.id }
        val oIds = doc.objects(page).mapTo(HashSet()) { it.id }
        val s = strokes.filterTo(LinkedHashSet()) { it in sIds }
        val o = objects.filterTo(LinkedHashSet()) { it in oIds }
        if (s.size != strokes.size || o.size != objects.size) { if (s.isEmpty() && o.isEmpty()) clear() else set(page, s, o) }
    }
}

/** Current line look of the first selected arrow / mind-map edge, for the options sheet. */
@Immutable
data class LineInfo(val style: ArrowStyle, val head: HeadStyle, val width: Float, val argb: Int)

private fun lineOf(o: PageObject): LineInfo? = when {
    o is ArrowObj -> LineInfo(o.style, o.head, o.width, o.argb)
    o is MindNode && !o.isRoot -> LineInfo(o.edge.style, o.edge.head, o.edge.width, if (o.edge.argb != 0) o.edge.argb else o.argb)
    else -> null
}

/** Summary for the action bar. */
@Immutable
data class SelectionInfo(
    val page: Int,
    val strokes: Int,
    val objects: Int,
    val canEditText: Boolean,
    val isImage: Boolean,
    val mindNodes: Int,
    val allLocked: Boolean,
    val hasColor: Boolean,
    val opacity: Float = 1f,
    val texts: Int = 0,
    val lines: Int = 0,
    val line: LineInfo? = null,
    val grouped: Boolean = false,
    val groupName: String = "",
    val groupArgb: Int = 0,
) {
    val count get() = strokes + objects

    companion object {
        fun of(sel: SelectionModel, doc: InkDocument?): SelectionInfo? {
            if (doc == null || sel.isEmpty) return null
            val objs = sel.selectedObjects(doc)
            val locked = objs.isNotEmpty() && sel.strokes.isEmpty() && objs.all { it.locked }
            return SelectionInfo(
                page = sel.page, strokes = sel.strokes.size, objects = objs.size,
                canEditText = objs.size == 1 && sel.strokes.isEmpty() && (objs[0] is TextBox || objs[0] is MindNode),
                isImage = objs.size == 1 && sel.strokes.isEmpty() && objs[0] is ImageObj,
                mindNodes = objs.count { it is MindNode }, allLocked = locked,
                hasColor = sel.strokes.isNotEmpty() || objs.any { it.colorArgb != null },
                opacity = objs.firstOrNull()?.alpha ?: 1f,
                texts = objs.count { it is TextBox },
                lines = objs.count { it is ArrowObj || (it is MindNode && !it.isRoot) },
                line = objs.firstNotNullOfOrNull { lineOf(it) },
                grouped = objs.any { it.group != 0L },
                groupName = objs.firstOrNull { it.group != 0L }?.meta?.groupName.orEmpty(),
                groupArgb = objs.firstOrNull { it.group != 0L }?.meta?.groupArgb ?: 0,
            )
        }
    }
}
