package vn.noteri

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.design.paper.AnswerLayouts
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.ViewState
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.Answers
import vn.noteri.feature.editor.objects.PagePaper
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.ui.AddPaperSheet
import vn.noteri.feature.editor.ui.EditorMenu
import vn.noteri.feature.editor.ui.PageStrip

/** Answer sheets: every format empty and partly filled, on light, coloured and dark paper, in the editor and at phone zoom. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h700dp-xxhdpi")
class P42SheetsScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun filled(style: PaperStyle, share: Float = 0.6f): Answers {
        val a = AnswerLayouts.of(style)!!; var m = emptyMap<String, Int>(); val rnd = java.util.Random(7)
        val perGroup = a.bubbles.groupBy { it.group }
        for ((i, g) in a.groups.withIndex()) {
            if (g.part == 3 && g.column == 3 && g.question % 2 == 0) continue
            if (g.part == 0 || g.question < share * a.parts.first { it.part == g.part }.questions) m = a.choose(m, perGroup.getValue(i).let { it[rnd.nextInt(it.size)] })
        }
        return Answers(2, style, m)
    }

    private fun bitmap(paper: Paper, objects: List<PageObject>, px: Int = 1240): Bitmap =
        PageRenderer().renderBitmap(paper, PageLayout.PAGE_W, PageLayout.PAGE_W / paper.aspect, emptyList(), px, objects = objects)

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) { content() } } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p42s_$name.png")
    }

    private fun pair(name: String, style: PaperStyle, color: Int = 0) = shot(name, dark = color != 0) {
        Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (o in listOf(emptyList(), listOf<PageObject>(filled(style))))
                Image(bitmap(Paper(style, colorIndex = color), o).asImageBitmap(), null, Modifier.weight(1f), contentScale = ContentScale.FillWidth)
        }
    }

    @Test @Config(qualifiers = "w1000dp-h710dp-xhdpi") fun s18() = pair("1_18_4_6", PaperStyle.ANSWERS_18)
    @Test @Config(qualifiers = "w1000dp-h710dp-xhdpi") fun s12() = pair("2_12_4_6", PaperStyle.ANSWERS_12)
    @Test @Config(qualifiers = "w1000dp-h710dp-xhdpi") fun s40() = pair("3_40_8_6", PaperStyle.ANSWERS_THPT)
    @Test @Config(qualifiers = "w1000dp-h710dp-xhdpi") fun hsg() = pair("4_40_16_12", PaperStyle.ANSWERS_HSG)
    @Test @Config(qualifiers = "w1000dp-h710dp-xhdpi") fun s50() = pair("5_50", PaperStyle.ANSWERS_50)
    @Test @Config(qualifiers = "w1000dp-h710dp-xhdpi") fun board() = pair("6_board", PaperStyle.ANSWERS_18, vn.noteri.core.design.PaperColors.all.lastIndex)

    /** The picker's size, where letters are left out. */
    @Test fun previews() = shot("7_previews") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (row in AnswerLayouts.styles.chunked(3)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (s in row) PaperPreview(Paper(s), Modifier.weight(1f)); repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }

    private fun editor(name: String, dark: Boolean, resume: ViewState?, paper: Paper = Paper(PaperStyle.ANSWERS_18), objects: List<PageObject> = listOf(filled(paper.style))) {
        val doc = InkDocument(listOf(PageInk(emptyList())), initialObjects = listOf(objects))
        val quiet = object : SurfaceCallbacks {
            override fun commit(page: Int, stroke: vn.noteri.core.model.InkStroke) = Unit
            override fun eraseLive(page: Int, ids: Set<Long>) = Unit
            override fun eraseEnd() = Unit
            override fun undo() = Unit
            override fun redo() = Unit
            override fun visiblePage(page: Int) = Unit
            override fun stylusSeen() = Unit
        }
        val ui = P38Harness.ui().copy(title = "Đề Vật lí số 4", paper = paper)
        shot(name, dark) { EditorContent(ui, doc, quiet, "d", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, resume = resume) }
    }
    @Test fun phone() = editor("8_editor", false, null)
    @Test fun phoneDark() = editor("9_editor_dark", true, null)
    @Test fun phoneZoom() = editor("10_editor_zoom", false, ViewState(2.2f, 30f, 215f))
    @Test fun ownPaper() = editor("11_own_paper", false, null, Paper(PaperStyle.LINED), listOf(PagePaper.of(1, Paper(PaperStyle.ANSWERS_THPT)), filled(PaperStyle.ANSWERS_THPT)))

    @Test @Config(qualifiers = "w360dp-h900dp-xxhdpi") fun addPaper() = shot("13_add_paper") { AddPaperSheet(Paper(PaperStyle.ANSWERS_18), 2, {}) {} }
    @Test @Config(qualifiers = "w360dp-h900dp-xxhdpi") fun menu() = shot("14_menu", true) {
        EditorMenu(false, true, single = false, onNewPage = {}, onDeletePage = {}, onCalibrate = {}, onFinger = {}, onPalm = {}, onExport = {}, onMark = {}, onLink = {}, onAddPaper = {}) {}
    }

    @Test fun strip() {
        val doc = InkDocument(List(3) { PageInk(emptyList()) }, initialObjects = listOf(emptyList(), listOf(PagePaper.of(1, Paper(PaperStyle.ANSWERS_50)), filled(PaperStyle.ANSWERS_50))))
        shot("12_strip") { PageStrip(doc, Paper(PaperStyle.LINED), 1, {}, {}) {} }
    }
}
