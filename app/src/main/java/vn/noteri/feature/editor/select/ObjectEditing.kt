package vn.noteri.feature.editor.select

import androidx.compose.runtime.Immutable
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.objects.Crop
import vn.noteri.feature.editor.objects.ImageObj
import vn.noteri.feature.editor.objects.ImageStore
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.undo.Command

/**
 * A text box, sticky or mind-map node being typed. [objectId] 0 = not created yet; it will get [newId]. [x],[y] = the tap
 * (the caret goes there in existing text; NaN = to the end).
 */
@Immutable
data class TextEdit(
    val page: Int, val objectId: Long, val x: Float, val y: Float, val text: String, val argb: Int, val size: Float,
    val bold: Boolean, val mind: Boolean, val parentId: Long = 0L,
    /** Sticky paper: [argb] is the paper colour. */
    val sticky: Boolean = false,
    val newId: Long = 0L,
) {
    val id get() = if (objectId != 0L) objectId else newId
}

/** A tap of the image tool waiting for a picture. */
@Immutable
data class ImagePrompt(val page: Int, val x: Float, val y: Float)

/**
 * Turns user intents (type text, add a node, delete the selection…) into undoable commands on the open document.
 * [push] applies a command and records it; [pageWidth] is the page width in points.
 */
class ObjectEditing(
    private val doc: () -> InkDocument?,
    private val push: (Command) -> Unit,
    val selection: SelectionModel,
    private val pageWidth: Float = 595f,
    /** Line look for new mind-map children (the mind tool's popup). */
    private val mindEdge: () -> EdgeSpec = { EdgeSpec() },
) {
    // ---- text ----

    fun textEditFor(page: Int, objectId: Long, x: Float, y: Float, argb: Int, size: Float, bold: Boolean): TextEdit {
        val d = doc()
        val o = if (objectId != 0L && d != null) d.objects(page).firstOrNull { it.id == objectId } else null
        return when (o) {
            is TextBox -> TextEdit(page, o.id, x, y, o.text, if (o.isSticky) o.paper else o.argb, o.fontSize, o.bold, false, sticky = o.isSticky)
            is MindNode -> TextEdit(page, o.id, x, y, o.text, o.argb, o.fontSize(), false, true, o.parentId)
            else -> TextEdit(page, 0L, x, y, "", argb, size, bold, false, newId = newId())
        }
    }

    /** Sticky tool tap: a new paper centred on ([x],[y]). */
    fun stickyEditFor(page: Int, x: Float, y: Float, paper: Int, size: Float) = TextEdit(page, 0L, x, y, "", paper, size, false, false, sticky = true, newId = newId())

    /** Mind-map tap: a new root at the tap ([parentId] 0) or a child of that node. */
    fun mindEditFor(page: Int, parentId: Long, x: Float, y: Float, argb: Int): TextEdit {
        val parent = doc()?.objects(page)?.firstOrNull { it.id == parentId } as? MindNode
        return TextEdit(page, 0L, x, y, "", parent?.argb ?: argb, MindNode.TEXT, false, true, parent?.id ?: 0L, newId = newId())
    }

    private fun newId() = doc()?.newId() ?: 0L

    fun confirmText(e: TextEdit, text: String, argb: Int, size: Float, bold: Boolean) {
        plan(e.copy(text = text, argb = argb, size = size, bold = bold), live = false)?.let(push)
    }

    /**
     * What [e] does to its page. [live] = while typing: the text exactly as typed, an object left empty still shows and an
     * untouched one stays as it is. Otherwise the undo step for the whole session, null when there is nothing to keep.
     */
    fun plan(e: TextEdit, live: Boolean): EditItems? {
        val d = doc() ?: return null
        if (e.page !in 0 until d.pageCount) return null
        val text = if (live) e.text else e.text.trim('\n', ' ')
        val old = if (e.objectId != 0L) d.objects(e.page).firstOrNull { it.id == e.objectId } ?: return null else null
        val sticky = if (old is TextBox) old.isSticky else e.sticky
        // An old sticky keeps its blank paper; anything else without text goes, or never comes.
        if (!live && text.isEmpty() && !(old != null && sticky)) return old?.let { EditItems(e.page, objects = listOf(Change(it, null))) }
        return when (old) {
            is TextBox -> {
                val next = if (sticky) old.copy(text = text, paper = e.argb, fontSize = e.size) else old.copy(text = text, argb = e.argb, fontSize = e.size, bold = e.bold)
                if (next != old) SelectionActions.replace(e.page, old, if (sticky) next.fitted(pageWidth) else next.fitted())
                else if (live) SelectionActions.replace(e.page, old, old) else null
            }
            is MindNode -> {
                val next = old.copy(text = text, argb = e.argb)
                if (next != old) SelectionActions.replace(e.page, old, next.fitted()) else if (live) SelectionActions.replace(e.page, old, old) else null
            }
            null -> when {
                sticky -> SelectionActions.add(e.page, TextBox.sticky(e.newId, e.x, e.y, pageWidth, text, e.argb, e.size))
                e.mind -> mindPlan(d, e, text)
                else -> SelectionActions.add(e.page, TextBox.placed(e.newId, e.x, e.y, pageWidth, text, e.argb, e.size, e.bold))
            }
            else -> null
        }
    }

    private fun mindPlan(d: InkDocument, e: TextEdit, text: String): EditItems {
        val parent = d.objects(e.page).firstOrNull { it.id == e.parentId } as? MindNode
            ?: return SelectionActions.add(e.page, MindNode.create(e.newId, e.x, e.y, text, e.argb, 0L))
        val node = MindNode.create(e.newId, parent.frame.x + parent.frame.w + CHILD_GAP, parent.frame.cy, text, e.argb, parent.id).copy(edge = mindEdge())
        // Add the child and re-tidy its tree in one undo step.
        val tree = SelectionActions.mindMapOf(d, e.page, listOf(parent)) + node
        return SelectionActions.addWithLayout(e.page, node, SelectionActions.autoLayout(d, e.page, tree))
    }

    private companion object { const val CHILD_GAP = 80f }

    // ---- images ----

    fun placeImage(p: ImagePrompt, fileId: String, pxW: Int, pxH: Int) {
        val d = doc() ?: return
        val frame = ImageStore.placedFrame(p.x, p.y, pxW, pxH, pageWidth)
        val img = ImageObj(d.newId(), frame, fileId)
        push(SelectionActions.add(p.page, img))
        selection.set(p.page, emptySet(), setOf(img.id))
    }

    // ---- selection actions ----

    fun delete() { val d = doc() ?: return; SelectionActions.delete(d, selection)?.let { push(it); selection.clear() } }

    fun duplicate() {
        val d = doc() ?: return
        val r = SelectionActions.duplicate(d, selection) ?: return
        val page = selection.page
        push(r.edit)
        selection.set(page, r.strokeIds, r.objectIds)
    }

    fun recolor(argb: Int) { val d = doc() ?: return; SelectionActions.recolor(d, selection, argb)?.let(push) }

    fun toggleLock() {
        val d = doc() ?: return
        val objs = selection.selectedObjects(d)
        val lock = objs.any { !it.locked }
        SelectionActions.setLocked(d, selection, lock)?.let(push)
    }

    fun setAlpha(alpha: Float) { val d = doc() ?: return; SelectionActions.setAlpha(d, selection, alpha)?.let(push) }
    fun textStep(bigger: Boolean) {
        val d = doc() ?: return
        SelectionActions.textStep(d, selection, if (bigger) SelectionActions.TEXT_STEP else 1f / SelectionActions.TEXT_STEP)?.let(push)
    }
    fun order(toFront: Boolean) { val d = doc() ?: return; ReorderObjects.of(d, selection, toFront)?.let(push) }
    fun group(name: String, argb: Int) { val d = doc() ?: return; SelectionActions.group(d, selection, name, argb)?.let(push) }
    fun ungroup() { val d = doc() ?: return; SelectionActions.ungroup(d, selection)?.let(push) }
    fun groupStyle(name: String, argb: Int) { val d = doc() ?: return; SelectionActions.groupStyle(d, selection, name, argb)?.let(push) }
    fun lineStyle(style: ArrowStyle?, head: HeadStyle?, width: Float?, argb: Int?) {
        val d = doc() ?: return
        SelectionActions.lineStyle(d, selection, style, head, width, argb)?.let(push)
    }

    fun flip(horizontal: Boolean) { val d = doc() ?: return; SelectionActions.flip(d, selection, horizontal)?.let(push) }
    fun crop(c: Crop) { val d = doc() ?: return; SelectionActions.crop(d, selection, c)?.let(push) }

    /** "Làm thẳng dòng" / "Làm gọn" on the selected strokes: one undo step. */
    fun tidyInk(straighten: Boolean) {
        val d = doc() ?: return
        val src = selection.selectedStrokes(d)
        val out = if (straighten) InkTidy.straighten(src) else InkTidy.neaten(src)
        val changes = src.indices.filter { out[it] !== src[it] }.map { Change(src[it], out[it]) }
        if (changes.isNotEmpty()) push(EditItems(selection.page, changes))
    }

    fun autoLayout() {
        val d = doc() ?: return
        val all = SelectionActions.mindMapOf(d, selection.page, selection.selectedObjects(d))
        SelectionActions.autoLayout(d, selection.page, all)?.let(push)
    }

    /** The single selected object, for the crop sheet and text editing. */
    fun single(): PageObject? { val d = doc() ?: return null; return selection.selectedObjects(d).singleOrNull() }
}
