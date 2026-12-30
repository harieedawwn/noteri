package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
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
import vn.noteri.feature.library.ChangePaperBody
import vn.noteri.feature.library.CreateTiles
import vn.noteri.feature.library.NewPageBody
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.settings.SettingsActions
import vn.noteri.feature.settings.SettingsContent
import vn.noteri.feature.settings.SettingsModel
import vn.noteri.feature.settings.SettingsPage

/** v6: "Tạo mới", the notebook setup with its live preview, joined pages. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-port-xxhdpi")
class P42CreateScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, tone: Tone = Tone.Light, palette: Int = 0, after: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = tone != Tone.Light, look = Palettes.look(tone, palette, 150f, 0.6f)) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) { content() } } }
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        after(); rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/p42_c_$name.png")
    }

    private val lined = Paper(PaperStyle.MARGIN, colorIndex = 1)
    @Composable private fun create() = NoteriSheet({}, "Tạo mới") { CreateTiles({}, {}, {}, {}, {}, {}, lastPaper = lined) }
    @Composable private fun setup(p: Paper, name: String = "") = NoteriSheet({}, roomy = true) { NewPageBody(p, { _, _ -> }, name) }

    @Test fun createLight() = shot("01_create") { create() }
    @Test fun createDim() = shot("02_create_dim", Tone.Dim, 6) { create() }
    @Test fun createDark() = shot("03_create_dark", Tone.Dark) { create() }
    @Test @Config(qualifiers = LAND) fun createLand() = shot("04_create_land") { create() }

    @Test fun setupLined() = shot("05_lined") { setup(Paper(PaperStyle.LINED), "Vật lý 12") }
    @Test fun setupOly() = shot("06_oly", Tone.Dim, 6) { setup(Paper(PaperStyle.OLY, colorIndex = 1), "Tập viết") }
    @Test fun setupExam() = shot("07_exam") { setup(Paper(PaperStyle.EXAM_THPT)) }
    @Test fun setupBoard() = shot("08_board", Tone.Dark) { setup(Paper(PaperStyle.GRID, colorIndex = 6), "Hình học không gian") }
    @Test fun setupCornell() = shot("09_cornell") { setup(Paper(PaperStyle.CORNELL, colorIndex = 3, density = PaperDensity.LOOSE), "Lịch sử") }
    @Test fun setupPages() = shot("10_pages", after = { rule.onNodeWithText("A4, nối trang").performClick() }) { setup(Paper(PaperStyle.LINED, colorIndex = 1), "Nhật ký") }
    @Test fun setupLong() = shot("11_long", Tone.Dark, after = { rule.onNodeWithText("Một trang dài").performClick() }) { setup(Paper(PaperStyle.DOTS, PaperSize.INFINITE), "Ý tưởng") }
    @Test @Config(qualifiers = LAND) fun setupLand() = shot("12_land") { setup(Paper(PaperStyle.MARGIN), "Toán 12") }
    @Test @Config(qualifiers = TABLET) fun setupTablet() = shot("13_tablet", Tone.Dim, 6) { setup(Paper(PaperStyle.LINED, colorIndex = 1), "Toán 12") }
    @Test fun setupSquare() = shot("14_square") { setup(Paper(PaperStyle.MILLI, PaperSize.SQUARE)) }
    @Test fun changePaper() = shot("15_change") {
        NoteriSheet({}, roomy = true) { ChangePaperBody(Doc("a", null, DocKind.NOTEBOOK, "Hoá học 12", Paper(PaperStyle.MUSIC), 3, 0, 0, 0, 0, 0)) {} }
    }
    @Test @Config(qualifiers = "w360dp-h2100dp-xhdpi") fun settings() = shot("16_settings", after = { rule.onNodeWithText("Giấy cho trang mới").performClick() }) {
        SettingsContent(SettingsModel(paper = lined), SettingsActions(), {}, SettingsPage.Library)
    }

    /** A page that filled up: the next one is already there, the counter does not count it. */
    @Test fun joinedPages() {
        val doc = InkDocument(listOf(PageInk((0 until 9).map { P38Harness.scribble(it + 1L, 70f, 90f + it * 80f) }))).also { it.appendNext() }
        val calls = object : SurfaceCallbacks {
            override fun commit(page: Int, stroke: InkStroke) = Unit
            override fun eraseLive(page: Int, ids: Set<Long>) = Unit
            override fun eraseEnd() = Unit
            override fun undo() = Unit
            override fun redo() = Unit
            override fun visiblePage(page: Int) = Unit
            override fun stylusSeen() = Unit
        }
        shot("17_joined") {
            EditorContent(EditorUi(loading = false, title = "Vật lý 12", paper = Paper(PaperStyle.LINED, colorIndex = 1), pageCount = doc.keptCount, toolId = "pen"), doc, calls, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {})
        }
    }

    private companion object {
        const val LAND = "w780dp-h360dp-land-xhdpi"
        const val TABLET = "w820dp-h1180dp-port-xhdpi"
    }
}
