package vn.noteri.feature.editor

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.select.ObjectEditing
import vn.noteri.feature.editor.select.TextEdit
import vn.noteri.feature.editor.select.Typing
import vn.noteri.feature.editor.tools.MindTool
import vn.noteri.feature.editor.tools.StickyTool
import vn.noteri.feature.editor.tools.TextTool
import vn.noteri.feature.editor.undo.Command

/**
 * Typing on the page: starts a session for a tap, follows the text and its look, and turns the whole session into one
 * undo step when it ends. [drafted] = the page needs an autosave although the document has not changed.
 */
class TypingController(
    private val ui: MutableStateFlow<EditorUi>, private val doc: () -> InkDocument?, private val editing: () -> ObjectEditing?,
    private val push: (Command) -> Unit, private val drafted: () -> Unit = {},
) {
    val typing = Typing(doc) { editing()?.plan(it, live = true) }
    private var saved = false

    fun text(page: Int, objectId: Long, x: Float, y: Float) = begin { u, e ->
        val b = u.brushFor(TextTool)
        e.textEditFor(page, objectId, x, y, b.argb, if (u.noteKind) b.size * EditorViewModel.NOTE_TEXT_SCALE else b.size, u.bold)
    }

    fun mind(page: Int, parentId: Long, x: Float, y: Float) = begin { u, e -> e.mindEditFor(page, parentId, x, y, u.brushFor(MindTool).argb) }

    fun sticky(page: Int, x: Float, y: Float) = begin { u, e -> u.brushFor(StickyTool).let { e.stickyEditFor(page, x, y, it.argb, it.size) } }

    private fun begin(make: (EditorUi, ObjectEditing) -> TextEdit) {
        end()
        val e = make(ui.value, editing() ?: return)
        saved = false
        typing.start(e)
        ui.update { it.copy(textEdit = e) }
    }

    /** A key: only the surface follows it, the screen does not recompose. */
    fun typed(text: String) {
        val e = typing.edit ?: return
        if (e.text == text) return
        typing.change(e.copy(text = text))
        draft(e.page)
    }

    fun style(argb: Int, size: Float, bold: Boolean) {
        val e = typing.edit?.copy(argb = argb, size = size, bold = bold) ?: return
        typing.change(e)
        ui.update { it.copy(textEdit = e) }
        draft(e.page)
    }

    fun end() {
        val e = typing.stop() ?: return
        ui.update { it.copy(textEdit = null, bold = if (e.mind || e.sticky) it.bold else e.bold, tick = it.tick + 1) }
        val cmd = editing()?.plan(e, live = false)
        // Nothing to keep: what autosave wrote meanwhile has to go again.
        if (cmd != null) push(cmd) else if (saved) draft(e.page)
        typing.onChange()
    }

    private fun draft(page: Int) { saved = true; doc()?.draft(page); drafted() }

    /** The page [typing] is on, when it would leave something there. */
    val page: Int get() = typing.edit?.takeIf { editing()?.plan(it, live = false) != null }?.page ?: -1

    /** Objects of [page] as they would be if the session ended now: what autosave writes. */
    fun applied(page: Int): List<PageObject> {
        val now = doc()?.objects(page).orEmpty()
        val e = typing.edit?.takeIf { it.page == page } ?: return now
        return editing()?.plan(e, live = false)?.appliedTo(now) ?: now
    }
}
