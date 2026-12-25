package vn.noteri

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.InkColors
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.select.ObjectActions
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.ui.DockOps
import kotlin.math.sin

/** The editor on a small in-memory view model: enough of it to move the dock, use pens and hide tools. */
class P38Harness(start: EditorUi) {
    val state = MutableStateFlow(start)
    /** What would be on disk. */
    var savedDock: String? = null
    var savedPos: DockPos? = null
    val touched = ArrayList<String>()

    val doc = InkDocument(listOf(PageInk(listOf(scribble(1, 60f, 140f), scribble(2, 60f, 240f)))), initialObjects = listOf(emptyList()))

    private val callbacks = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) { touched += "commit" }
        override fun eraseLive(page: Int, ids: Set<Long>) { touched += "erase$ids" }
        override fun eraseEnd() { touched += "eraseEnd" }
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
        override fun drawing(active: Boolean) { touched += "drawing=$active" }
    }

    private val ops = DockOps(
        onPen = { k ->
            state.value.dockLayout.let { l -> val p = l.pen(k)!!; val t = ToolRegistry.forInk(p.tool)
                state.value = state.value.copy(dockLocal = l, toolId = t.id, penKey = k, dockCompact = false, toolBrushes = state.value.toolBrushes + (t.id to BrushPref(p.argb, p.size))) }
        },
        onLayout = { l, save -> state.value = state.value.copy(dockLocal = l); if (save) savedDock = l.encode() },
        onPenSize = { s, save -> state.value.let { u -> val l = u.dockLayout; val p = l.pen(u.dockKey(l))!!
            val n = l.update(p.key, p.tool, p.argb, s); state.value = u.copy(dockLocal = n); if (save) savedDock = n.encode() } },
    )

    @Composable
    fun Content(ui: EditorUi) = EditorContent(ui, doc, callbacks, "d1", {}, { id -> state.value = state.value.copy(toolId = id, dockCompact = false) }, { _, _ -> }, {}, {}, {}, {}, {}, {},
        actions = ObjectActions(dock = ops, onDockPos = { _, p -> savedPos = p }))

    companion object {
        fun ui(pos: DockPos = DockPos(), tool: String = "pen", dock: DockLayout? = null, ink: InkSettings = InkSettings()) = EditorUi(
            loading = false, title = "Vật lí 12", paper = Paper(PaperStyle.LINED, colorIndex = 1), pageCount = 1, toolId = tool, dockCompact = false,
            ink = ink.copy(dockPortrait = pos, dockLandscape = pos, dockLandscapeSet = true, dock = dock))

        fun scribble(id: Long, x: Float, y: Float): InkStroke {
            val n = 60
            val p = FloatArray(n * InkStroke.STRIDE)
            for (i in 0 until n) {
                val o = i * InkStroke.STRIDE
                p[o] = x + i * 6f; p[o + 1] = y + 14f * sin(i * 0.5f); p[o + 2] = i * 8f; p[o + 3] = 0.5f; p[o + 4] = -1f; p[o + 5] = -1f
            }
            return InkStroke(id, InkTool.PEN, InkColors.all[1].toArgb(), 2f, p)
        }
    }
}
