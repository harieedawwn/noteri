package vn.noteri

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.MindMapLayout
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.select.SelectionInfo
import vn.noteri.feature.editor.select.SelectionModel
import kotlin.math.sin

/** P07: selection with action bar, a mind map, a Giấy note in typing mode; plus text placement at the tap. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P07ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val noop = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
        override fun drawing(active: Boolean) = Unit
    }

    private fun scribble(id: Long, x: Float, y: Float): InkStroke {
        val n = 60
        val p = FloatArray(n * InkStroke.STRIDE)
        for (i in 0 until n) {
            val o = i * InkStroke.STRIDE
            p[o] = x + i * 3f; p[o + 1] = y + 14f * sin(i * 0.5f); p[o + 2] = i * 8f; p[o + 3] = 0.5f; p[o + 4] = -1f; p[o + 5] = -1f
        }
        return InkStroke(id, InkTool.PEN, InkColors.all[1].toArgb(), 2f, p)
    }

    private fun render(name: String, doc: InkDocument, ui: EditorUi, sel: SelectionModel = SelectionModel(), dark: Boolean = false) {
        rule.setContent {
            NoteriTheme(dark = dark) {
                EditorContent(ui, doc, noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, selection = sel)
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun selectionWithActionBar() {
        val ink = listOf(scribble(1, 60f, 120f), scribble(2, 80f, 400f))
        val objs: List<PageObject> = listOf(
            TextBox.placed(3, 60f, 190f, 595f, "Công thức chu kỳ dao động điều hoà của con lắc lò xo", InkColors.all[0].toArgb(), 20f, true),
            ShapeObj(4, ShapeKind.RECT, Frame(300f, 260f, 200f, 90f, 0.2f), InkColors.all[2].toArgb(), 3f),
            ArrowObj(5, floatArrayOf(120f, 330f, 200f, 300f, 290f, 320f), ArrowStyle.CURVE, argb = InkColors.all[3].toArgb(), width = 3f),
        )
        val doc = InkDocument(listOf(PageInk(ink)), initialObjects = listOf(objs))
        val sel = SelectionModel().also { it.set(0, setOf(1L), setOf(3L, 4L)) }
        val ui = EditorUi(loading = false, title = "Chọn vùng", paper = Paper(PaperStyle.LINED, colorIndex = 1), pageCount = 1,
            toolId = "cursor", dockCompact = false, selection = SelectionInfo.of(sel, doc))
        render("p07_selection", doc, ui, sel)
    }

    @Test fun mindMap() {
        val items = listOf(
            MindMapLayout.Item(1, 0, 40f, 300f, 100f, 40f), MindMapLayout.Item(2, 1, 0f, 0f, 100f, 36f), MindMapLayout.Item(3, 1, 0f, 0f, 100f, 36f),
            MindMapLayout.Item(4, 1, 0f, 0f, 100f, 36f), MindMapLayout.Item(5, 3, 0f, 0f, 100f, 36f), MindMapLayout.Item(6, 3, 0f, 0f, 100f, 36f),
        )
        val pos = MindMapLayout.layout(items)
        val names = mapOf(1L to "Dao động cơ", 2L to "Con lắc lò xo", 3L to "Con lắc đơn", 4L to "Năng lượng", 5L to "Chu kỳ", 6L to "Biên độ")
        val colors = InkColors.all.map { it.toArgb() }
        val nodes = items.map { i ->
            val p = pos.getValue(i.id)
            MindNode(i.id, Frame(p.x, p.y, i.w, i.h), names.getValue(i.id), colors[(i.id % 5).toInt()], i.parentId).fitted()
        }
        val doc = InkDocument(listOf(PageInk()), initialObjects = listOf(nodes))
        val sel = SelectionModel().also { it.set(0, emptySet(), setOf(3L)) }
        val ui = EditorUi(loading = false, title = "Sơ đồ tư duy", paper = Paper(PaperStyle.DOTS, colorIndex = 1), pageCount = 1, toolId = "mind",
            dockCompact = false, selection = SelectionInfo.of(sel, doc))
        render("p07_mindmap", doc, ui, sel)
    }

    @Test fun noteInTypingMode() {
        val text = TextBox.placed(1, 30f, 40f, 595f, "Việc cần làm: mua sữa, trả sách thư viện, ôn Giải tích 2", InkColors.all[0].toArgb(), 18f * 1.5f, false)
        val doc = InkDocument(listOf(PageInk()), initialObjects = listOf(listOf(text)))
        val ui = EditorUi(loading = false, title = "", paper = Paper(PaperStyle.BLANK, PaperSize.SQUARE, colorIndex = 2), pageCount = 1,
            toolId = "text", noteKind = true)
        render("p07_note", doc, ui, dark = true)
    }

    @Test fun textIsPlacedExactlyAtTheTap() {
        val t = TextBox.placed(1, 120f, 300f, 595f, "Xin chào", 0, 18f, false)
        assertEquals(120f, t.frame.x, 0f); assertEquals(300f, t.frame.y, 0f)
        assertTrue(t.frame.h >= 18f && t.frame.w >= TextBox.MIN_W)
        val edge = TextBox.placed(2, 570f, 10f, 595f, "Sát mép phải", 0, 18f, false)
        assertTrue(edge.frame.x + edge.frame.w <= 595f && edge.frame.w >= TextBox.MIN_W)
        val long = TextBox.placed(3, 20f, 20f, 595f, "Dòng một rất dài ".repeat(20), 0, 18f, false)
        assertTrue(long.frame.h > 3 * 18f) // wraps into several lines
    }
}
