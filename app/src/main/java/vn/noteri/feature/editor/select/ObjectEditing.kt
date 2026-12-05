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

/** A text/mind-node being typed (the text sheet shows it). [objectId] 0 = not created yet. */
@Immutable
data class TextEdit(
    val page: Int, val objectId: Long, val x: Float, val y: Float, val text: String, val argb: Int, val size: Float,
    val bold: Boolean, val mind: Boolean, val parentId: Long = 0L,
    /** Sticky paper: [argb] is the paper colour. */
    val sticky: Boolean = false,
)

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
            is TextBox -> TextEdit(page, o.id, o.frame.x, o.frame.y, o.text, if (o.isSticky) o.paper else o.argb, o.fontSize, o.bold, false, sticky = o.isSticky)
            is MindNode -> TextEdit(page, o.id, o.frame.x, o.frame.y, o.text, o.argb, o.fontSize(), false, true, o.parentId)
            else -> TextEdit(page, 0L, x, y, "", argb, size, bold, false)
        }
    }

    /** Sticky tool tap: a new paper centred on ([x],[y]). */
    fun stickyEditFor(page: Int, x: Float, y: Float, paper: Int, size: Float) = TextEdit(page, 0L, x, y, "", paper, size, false, false, sticky = true)

    /** Mind-map tap: a new root at the tap ([parentId] 0) or a child of that node. */
    fun mindEditFor(page: Int, parentId: Long, x: Float, y: Float, argb: Int): TextEdit {
        val parent = doc()?.objects(page)?.firstOrNull { it.id == parentId } as? MindNode
        return TextEdit(page, 0L, x, y, "", parent?.argb ?: argb, MindNode.TEXT, false, true, parent?.id ?: 0L)
    }

    fun confirmText(e: TextEdit, text: String, argb: Int, size: Float, bold: Boolean) {
        val d = doc() ?: return
        val clean = text.trim('\n', ' ')
        val existing = if (e.objectId != 0L) d.objects(e.page).firstOrNull { it.id == e.objectId } else null
        when {
            // Back on a brand-new empty sticky puts nothing down; emptying an old sticky keeps the (blank) paper.
            existing == null && e.sticky && clean.isEmpty() -> Unit
            existing != null && clean.isEmpty() && !(existing is TextBox && existing.isSticky) ->
                push(EditItems(e.page, objects = listOf(Change(existing, null))))
            existing is TextBox && existing.isSticky -> push(SelectionActions.replace(e.page, existing, existing.copy(text = clean, paper = argb, fontSize = size).fitted(pageWidth)))
            existing is TextBox -> push(SelectionActions.replace(e.page, existing, existing.copy(text = clean, argb = argb, fontSize = size, bold = bold).fitted()))
            existing is MindNode -> push(SelectionActions.replace(e.page, existing, existing.copy(text = clean, argb = argb).fitted()))
            e.sticky -> push(SelectionActions.add(e.page, TextBox.sticky(d.newId(), e.x, e.y, pageWidth, clean, argb, size)))
            clean.isEmpty() -> Unit
            e.mind -> addMind(d, e, clean, argb)
            else -> push(SelectionActions.add(e.page, TextBox.placed(d.newId(), e.x, e.y, pageWidth, clean, argb, size, bold)))
        }
    }

    private fun addMind(d: InkDocument, e: TextEdit, text: String, argb: Int) {
        val parent = d.objects(e.page).firstOrNull { it.id == e.parentId } as? MindNode
        val node = if (parent == null) MindNode.create(d.newId(), e.x, e.y, text, argb, 0L)
        else MindNode.create(d.newId(), parent.frame.x + parent.frame.w + 80f, parent.frame.cy, text, argb, parent.id).copy(edge = mindEdge())
        if (parent == null) { push(SelectionActions.add(e.page, node)); return }
        // Add the child and re-tidy its tree in one undo step.
        val tree = SelectionActions.mindMapOf(d, e.page, listOf(parent)) + node
        val layout = SelectionActions.autoLayout(d, e.page, tree)
        push(SelectionActions.addWithLayout(e.page, node, layout))
    }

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
