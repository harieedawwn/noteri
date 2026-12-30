package vn.noteri

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.PageMarks
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.doc.PageInk
import vn.noteri.feature.editor.ui.ContentsOps
import vn.noteri.feature.editor.ui.EditorTopBar
import vn.noteri.feature.editor.ui.PageContents
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.links.LinkSheetContent

/** v6: contents, ribbon and link labels, link picker. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h700dp-xxhdpi")
class P41ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val doc = InkDocument(List(9) { PageInk(emptyList()) })
    private val marks = PageMarks({ doc }, UndoStack(doc)::push).apply {
        rename(0, "Mục tiêu học kì 2"); rename(2, "Dao động điều hoà"); toggle(4); rename(6, "Sóng cơ và giao thoa sóng")
        addLink(2, 180f, 160f, "a", "Tích phân từng phần"); addLink(2, 380f, 260f, "b", "Este")
    }
    private val docs = listOf("Tích phân từng phần" to DocKind.NOTEBOOK, "Đề cương Sinh học" to DocKind.PDF, "Newton" to DocKind.TEXT, "Este và lipit" to DocKind.NOTEBOOK)
        .mapIndexed { i, (t, k) -> Doc("d$i", null, k, t, Paper(), 3, 0, 0, 0, i.toLong(), 0) }

    private fun shot(name: String, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(16.dp)) { content() } } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p41_$name.png")
    }

    @Test fun contents() = shot("1_contents", false) { PageContents(marks.contents(), 2, ContentsOps()) {} }
    @Test fun contentsUnmarked() = shot("2_contents_dark", true) { PageContents(marks.contents(), 3, ContentsOps()) {} }
    @Test fun links() = shot("3_links", false) { LinkSheetContent(docs, docs.take(2), {}, { _, _ -> }) }
    @Test fun page() {
        val w = PageLayout.PAGE_W
        val bmp = PageRenderer().renderBitmap(Paper(), w, w * 1.414f, emptyList(), 900, withPaper = true, objects = doc.objects(2), page = 2)
        shot("4_page", false) { Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
    }
    @Test @Config(qualifiers = "w800dp-h300dp-xhdpi") fun bar() = shot("5_bar_tablet", false) { EditorTopBar("Vật lý 12", 2, 9, true, false, {}, {}, {}, {}, {}, marked = true, onMark = {}) }
}
