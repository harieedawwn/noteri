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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.feature.editor.select.SelectionInfo
import vn.noteri.feature.editor.select.SelectionModel
import kotlin.math.sin

/** P29: the 8-tool dock (portrait) and the dock on the right edge with the selection bar beside it (landscape). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P29ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val noop = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
    }

    private fun doc() = InkDocument(listOf(PageInk(listOf(scribble(1, 60f, 140f)))), initialObjects = listOf(emptyList()))

    private fun scribble(id: Long, x: Float, y: Float): InkStroke {
        val n = 60
        val p = FloatArray(n * InkStroke.STRIDE)
        for (i in 0 until n) {
            val o = i * InkStroke.STRIDE
            p[o] = x + i * 6f; p[o + 1] = y + 14f * sin(i * 0.5f); p[o + 2] = i * 8f; p[o + 3] = 0.5f; p[o + 4] = -1f; p[o + 5] = -1f
        }
        return InkStroke(id, InkTool.PEN, InkColors.all[1].toArgb(), 2f, p)
    }

    private val info = SelectionInfo(page = 0, strokes = 2, objects = 3, canEditText = false, isImage = false, mindNodes = 0, allLocked = false, hasColor = true)

    @Test fun dockWithEightToolsInPortrait() {
        val ui = EditorUi(loading = false, title = "Dao động điều hoà và sóng cơ học — ôn tập chương 1", paper = Paper(PaperStyle.LINED, colorIndex = 1),
            pageCount = 3, toolId = "pen", dockCompact = false)
        rule.setContent { NoteriTheme { EditorContent(ui, doc(), noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}) } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p29_dock_8_tools.png")
    }

    @Test fun dockOnTheRightEdgeWithSelectionBarBesideIt() {
        val ui = EditorUi(loading = false, title = "Vật lí 12", paper = Paper(PaperStyle.DOTS, colorIndex = 1), pageCount = 3, toolId = "cursor",
            dockCompact = false, selection = info, ink = InkSettings(dockPortrait = DockPos(1, 0.5f)))
        rule.setContent { NoteriTheme(dark = true) { EditorContent(ui, doc(), noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}) } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p29_dock_right_selection.png")
    }
}
