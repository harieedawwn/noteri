package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.components.FolderPocket
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.ObjMeta
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.select.ObjectOptionOps
import vn.noteri.feature.editor.select.ObjectOptionsContent
import vn.noteri.feature.editor.select.SelectionInfo
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.library.FolderIconPicker
import vn.noteri.feature.library.PaperPicker

/** P11 screenshots: options sheet, paper density + dark board, folder icons, editor with opacity/group outline. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P11ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { NoteriTheme(dark = dark) { content() } }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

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

    @Test fun optionsSheetForTextAndGroup() = shot("p11_options_text_dark_font13", true, 1.3f) {
        val sel = SelectionModel().also { it.set(0, emptySet(), setOf(1L, 2L)) }
        val meta = ObjMeta(alpha = 0.6f, group = 7, groupName = "Công thức dao động điều hoà", groupArgb = InkColors.all[2].toArgb())
        val doc = InkDocument(listOf(PageInk()), initialObjects = listOf(listOf(
            TextBox.placed(1, 40f, 40f, 595f, "Chu kỳ", InkColors.all[0].toArgb(), 20f, false).copy(meta = meta),
            ShapeObj(2, ShapeKind.RECT, Frame(40f, 120f, 100f, 60f), 0, meta = meta),
        )))
        Box(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(20.dp)) {
            ObjectOptionsContent(SelectionInfo.of(sel, doc)!!, ObjectOptionOps.None)
        }
    }

    @Test fun optionsSheetForArrow() = shot("p11_options_line_light", false) {
        val sel = SelectionModel().also { it.set(0, emptySet(), setOf(1L)) }
        val doc = InkDocument(listOf(PageInk()), initialObjects = listOf(listOf(
            ArrowObj(1, floatArrayOf(10f, 10f, 100f, 40f, 160f, 20f), ArrowStyle.CURVE, HeadStyle.FILLED, InkColors.all[3].toArgb(), 4f),
        )))
        Box(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(20.dp)) {
            ObjectOptionsContent(SelectionInfo.of(sel, doc)!!, ObjectOptionOps.None)
        }
    }

    @Test fun paperDensityAndBoardAndFolderIcons() = shot("p11_paper_icons_360_light", false) {
        val board = PaperColors.all.indexOf(PaperColors.board)
        Column(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PaperPicker(Paper(PaperStyle.GRID, PaperSize.A4, board, PaperDensity.TIGHT), {}, showSize = false)
            FolderIconPicker(2, 1, {})
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FolderPocket("Giải tích 1 — Đạo hàm và tích phân", "12 trang", 1, emptyList(), 1, {}, Modifier.width(150.dp), icon = FolderIcons.of(2)) { _, m -> PaperPreview(Paper(PaperStyle.LINED, colorIndex = 1), m) }
                FolderPocket("Đồ án", "3 trang", 3, emptyList(), 0, {}, Modifier.width(150.dp), icon = FolderIcons.of(1)) { _, _ -> }
            }
        }
    }

    @Test fun editorBoardWithOpacityGroupAndMindEdge() {
        val g = ObjMeta(group = 5, groupName = "Nhóm", groupArgb = InkColors.all[2].toArgb())
        val faded = ObjMeta(alpha = 0.35f)
        val root = MindNode(10, Frame(60f, 520f, 120f, 40f), "Gốc", InkColors.all[1].toArgb(), 0L).fitted()
        val child = MindNode(11, Frame(300f, 470f, 120f, 40f), "Nhánh gấp khúc", InkColors.all[3].toArgb(), 10L,
            edge = EdgeSpec(ArrowStyle.POLYLINE, HeadStyle.FILLED, 3f, 0)).fitted()
        val objs: List<PageObject> = listOf(
            TextBox.placed(1, 60f, 80f, 595f, "Mờ 35%", PaperColors.white.toArgb(), 28f, true).copy(meta = faded),
            ShapeObj(2, ShapeKind.RECT, Frame(60f, 200f, 160f, 90f), InkColors.all[1].toArgb(), 3f, meta = g),
            ShapeObj(3, ShapeKind.ELLIPSE, Frame(260f, 230f, 120f, 90f), InkColors.all[3].toArgb(), 3f, meta = g),
            root, child,
        )
        val doc = InkDocument(listOf(PageInk()), initialObjects = listOf(objs))
        val ui = EditorUi(loading = false, title = "Bảng tối — Giải tích 1 chương 3", paper = Paper(PaperStyle.LINED, colorIndex = PaperColors.all.indexOf(PaperColors.board), density = PaperDensity.LOOSE),
            pageCount = 1, lockCenter = true)
        rule.setContent {
            NoteriTheme(dark = false) { EditorContent(ui, doc, noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}) }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p11_editor_board.png")
    }
}
