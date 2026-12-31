package vn.noteri

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.flow.MutableStateFlow
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.TypingController
import vn.noteri.feature.editor.canvas.InkSurfaceView
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.TypingField
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.select.ObjectActions
import vn.noteri.feature.editor.select.ObjectEditing
import vn.noteri.feature.editor.select.SelectionInfo
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.undo.Command
import vn.noteri.feature.editor.undo.UndoStack

/** The editor with the real typing controller, surface and undo stack on an in-memory document. */
class TypingHarness(tool: String, objects: List<PageObject> = emptyList(), ink: List<InkStroke> = emptyList(), ui: (EditorUi) -> EditorUi = { it }) {
    val state = MutableStateFlow(ui(EditorUi(loading = false, title = "Vật lí 12", paper = Paper(PaperStyle.LINED, colorIndex = 1), pageCount = 1, toolId = tool)))
    val doc = InkDocument(listOf(PageInk(ink)), initialObjects = listOf(objects))
    val stack = UndoStack(doc)
    val selection = SelectionModel()
    val editing = ObjectEditing({ doc }, ::push, selection)
    val text = TypingController(state, { doc }, { editing }, ::push)
    val objects get() = doc.objects(0)

    fun push(c: Command) { stack.push(c); tick() }
    private fun tick() { state.value = state.value.let { it.copy(tick = it.tick + 1, selection = SelectionInfo.of(selection, doc)) } }

    private val callbacks = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
        override fun edit(cmd: Command) = push(cmd)
        override fun selectionChanged() = tick()
        override fun requestText(page: Int, objectId: Long, x: Float, y: Float) = text.text(page, objectId, x, y)
        override fun requestMind(page: Int, parentId: Long, x: Float, y: Float) = text.mind(page, parentId, x, y)
        override fun requestSticky(page: Int, x: Float, y: Float) = text.sticky(page, x, y)
        override fun typed(text: String) = this@TypingHarness.text.typed(text)
        override fun typingDone() = text.end()
    }

    @Composable
    fun Content(ui: EditorUi) = EditorContent(ui, doc, callbacks, "d1", {}, { id -> text.end(); state.value = state.value.copy(toolId = id) }, { _, _ -> }, {}, {}, {}, {}, {}, {},
        selection = selection, typing = text.typing, actions = ObjectActions(onTextStyle = text::style, onTextEnd = text::end))

    lateinit var activity: ComponentActivity
    val surface: InkSurfaceView get() = find(activity.window.decorView)!!
    val field: TypingField? get() = find(activity.window.decorView)

    /** Position in the window of a point of page 1. */
    fun at(x: Float, y: Float): androidx.compose.ui.geometry.Offset {
        val s = surface; val loc = IntArray(2); s.getLocationInWindow(loc)
        return androidx.compose.ui.geometry.Offset(loc[0] + s.transform.toScreenX(x), loc[1] + s.transform.toScreenY(s.layout.top(0) + y))
    }

    /** The keyboard comes up ([height] px) or goes (0). */
    fun keyboard(height: Int) {
        val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, height)).setVisible(WindowInsetsCompat.Type.ime(), height > 0).build()
        ViewCompat.dispatchApplyWindowInsets(activity.window.decorView, insets)
    }

    companion object {
        inline fun <reified T : View> find(root: View): T? = findView(root) { it is T } as T?
        fun findView(v: View, ok: (View) -> Boolean): View? {
            if (ok(v)) return v
            if (v is ViewGroup) for (i in 0 until v.childCount) findView(v.getChildAt(i), ok)?.let { return it }
            return null
        }
    }
}
