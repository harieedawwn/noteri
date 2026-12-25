package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.TapeObj
import vn.noteri.feature.editor.objects.TapeState
import vn.noteri.feature.editor.tools.TapeTool
import vn.noteri.feature.library.CreateTiles
import vn.noteri.feature.pdf.PageGeom
import vn.noteri.feature.pdf.PdfBackdrop
import vn.noteri.feature.pdf.PdfSource
import vn.noteri.feature.text.TextExportContent
import vn.noteri.feature.text.TextHistory
import vn.noteri.feature.text.TextScreen
import vn.noteri.feature.text.TextUi
import kotlin.math.sin

/** P39: text editor, both study modes, tape on a formula page and on a PDF, export sheet. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class P39ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val lesson = """
        # Định luật Newton
        Ba định luật mô tả **chuyển động** của vật *vĩ mô*.

        ## Định luật II
        - Gia tốc ==tỉ lệ thuận== với lực và ==tỉ lệ nghịch== với khối lượng
        - Công thức `F = m.a`
        - [x] Học thuộc công thức
        - [ ] Làm bài 5, 6 trang 42

        > Lực là nguyên nhân làm ==thay đổi vận tốc== của vật.

        ## Định luật III
        1. Hai lực ==cùng độ lớn==, ngược chiều
        2. Đặt vào hai vật khác nhau
    """.trimIndent()

    private fun shot(name: String) = rule.onRoot().captureRoboImage("build/outputs/roborazzi/p39_$name.png")
    private fun show(dark: Boolean, content: @Composable () -> Unit) { rule.setContent { NoteriTheme(dark = dark) { content() } }; rule.waitForIdle() }

    private var buffer: CharSequence = lesson
    private val history = TextHistory()
    private val typed = mutableStateMapOf<String, String>()
    @Composable private fun Screen(study: Boolean = false, title: String = "Vật lí 10, chương 2") =
        TextScreen(TextUi(loading = false, title = title, canUndo = true), history, { buffer }, { buffer = it }, {}, typed, {}, {}, startStudy = study)

    /** The text is styled on a worker before the editor appears. */
    private fun editorReady() { rule.waitUntil(20_000) { buffer !is String }; rule.waitForIdle() }

    @Test fun editor() { show(false) { Screen() }; editorReady(); shot("01_editor") }
    @Test fun editorDark() { show(true) { Screen() }; editorReady(); shot("02_editor_dark") }
    @Test fun editorEmpty() { buffer = ""; show(false) { Screen(title = "Ghi chú mới") }; editorReady(); shot("03_editor_empty") }

    @Test fun formatRowEditsTheText() {
        buffer = "gia tốc"; show(false) { Screen() }; editorReady()
        rule.onNodeWithContentDescription("Tiêu đề").performClick(); assertEquals("# gia tốc", buffer.toString())
        rule.onNodeWithContentDescription("Hoàn tác").performClick(); assertEquals("gia tốc", buffer.toString())
        rule.onNodeWithContentDescription("Che").performClick(); assertEquals("gia ==tốc==", buffer.toString())
    }

    @Test fun cover() {
        show(false) { Screen(study = true) }
        rule.onNodeWithContentDescription("Gia tốc đang che với lực và đang che với khối lượng").performTouchInput { down(Offset(width * 0.4f, height * 0.2f)); up() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Gia tốc tỉ lệ thuận với lực và đang che với khối lượng").assertExists()
        shot("04_cover")
        rule.onNodeWithText("Che lại").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Gia tốc đang che với lực và đang che với khối lượng").assertExists()
    }
    @Test fun coverDark() { show(true) { Screen(study = true) }; shot("05_cover_dark") }

    @Test fun recall() {
        show(false) { Screen(study = true) }
        rule.onNodeWithText("Gõ lại").performClick(); rule.waitForIdle(); shot("06_pick")
        rule.onNodeWithText("Định luật II").performClick(); rule.waitForIdle(); shot("07_type_empty")
        rule.onNode(hasSetTextAction()).performTextInput("lực làm thay đổi vận tốc của vật\nGia tốc tỉ lệ thuận với lực và tỉ lệ nghịch với khối lượng\ncông thức F=m.a")
        rule.waitForIdle(); shot("08_type")
        rule.onNodeWithText("So sánh").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("Thiếu 3 ý").assertExists() }.isSuccess }
        shot("09_result")
    }
    @Test fun backLeavesTheStudyScreenStepByStep() {
        buffer = "# A\nmột hai"; show(false) { Screen(study = true) }
        fun back() { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
        rule.onNodeWithText("A").performClick(); rule.waitForIdle(); rule.onNodeWithText("Phần khác").assertExists()
        back(); rule.onNodeWithText("2 ý").assertDoesNotExist(); rule.onNodeWithText("1 ý").assertExists()
        back(); rule.onNodeWithText("Gõ lại").assertDoesNotExist()
    }
    @Test fun compareDark() {
        typed["Định luật II#1"] = "gia tốc tỉ lệ thuận với lực"
        show(true) { Screen(study = true) }
        rule.onNodeWithText("Gõ lại").performClick(); rule.waitForIdle(); rule.onNodeWithText("Định luật II").performClick(); rule.waitForIdle(); rule.onNodeWithText("So sánh").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("Bài gốc").assertExists() }.isSuccess }
        shot("10_result_dark")
    }

    @Test fun exportSheet() { show(false) { Panel { TextExportContent("Vật lí", { lesson }) } }; shot("11_export") }
    @Test fun exportSheetDark() { show(true) { Panel { TextExportContent("Vật lí", { lesson }) } }; rule.onNodeWithText("PDF").performClick(); rule.waitForIdle(); shot("12_export_dark") }
    @Test fun create() { show(false) { Panel { CreateTiles({}, {}, {}, {}, {}, {}) } }; shot("13_create") }
    @Composable private fun Panel(content: @Composable () -> Unit) =
        Column(Modifier.fillMaxWidth().background(NoteriTheme.colors.surface).padding(Space.screen)) { content() }

    // ---- tape ----
    private object Quiet : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
    }

    private fun writing(id: Long, x: Float, y: Float, n: Int): InkStroke {
        val p = FloatArray(n * InkStroke.STRIDE) { InkStroke.NONE }
        for (i in 0 until n) { val o = i * InkStroke.STRIDE; p[o] = x + i * 3f; p[o + 1] = y + 9f * sin(i * 0.7f) * (if (i % 9 < 5) 1f else 0.4f); p[o + 2] = i * 8f }
        return InkStroke(id, InkTool.PEN, 0xFF24389C.toInt(), 2f, p)
    }

    private fun strips() = TapeTool.colors.mapIndexed { i, c -> TapeObj(20L + i, Frame(150f, 126f + i * 90f, 260f, 30f), c) }

    @Composable private fun Tape(tapes: TapeState, tool: String = "tape", pdf: Boolean = false) {
        val geom = if (pdf) listOf(PageGeom(595f, 842f, 0)) else null
        val doc = InkDocument(listOf(PageInk(List(4) { writing(1L + it, 60f, 141f + it * 90f, 120) })), geom, listOf(strips()))
        val bd = geom?.let { PdfBackdrop(Sheet, doc.geom!!, CoroutineScope(Dispatchers.Main.immediate), null, 64L * 1024 * 1024) }
        EditorContent(EditorUi(loading = false, title = "Công thức", paper = Paper(PaperStyle.LINED), pageCount = 1, toolId = tool, dockCompact = false, pdf = pdf), doc, Quiet, "d", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {},
            backdrop = bd, tapes = tapes)
    }

    private object Sheet : PdfSource {
        override val pageCount = 1
        override suspend fun pageSizes() = listOf(vn.noteri.feature.pdf.PdfPageSize(595f, 842f))
        override suspend fun render(page: Int, out: android.graphics.Bitmap, scale: Float, ox: Int, oy: Int) {
            val c = android.graphics.Canvas(out); c.drawColor(-1); c.translate(-ox.toFloat(), -oy.toFloat()); c.scale(scale, scale)
            val p = android.graphics.Paint(1).apply { textSize = 15f; color = 0xFF222222.toInt() }
            for (i in 0 until 24) c.drawText("Bài giảng dòng ${i + 1}: khối lượng, gia tốc và lực tác dụng lên vật", 50f, 60f + i * 30f, p)
        }
        override fun close() = Unit
    }

    @Test fun tapeClosed() { show(false) { Tape(TapeState()) }; shot("14_tape_closed") }
    @Test fun tapeOpen() { show(false) { Tape(TapeState().apply { openAll(listOf(20, 22)) }) }; shot("15_tape_open") }
    @Test fun tapeDark() { show(true) { Tape(TapeState().apply { toggle(21) }) }; shot("16_tape_dark") }
    @Test fun tapePdf() { show(false) { Tape(TapeState().apply { toggle(21) }, "cursor", pdf = true) }; repeat(20) { rule.waitForIdle(); Thread.sleep(50) }; shot("17_tape_pdf") }
    @Test fun tapePanel() { show(false) { Tape(TapeState()) }; rule.onNodeWithContentDescription("Băng che").performClick(); rule.waitForIdle(); shot("18_tape_panel") }
}
