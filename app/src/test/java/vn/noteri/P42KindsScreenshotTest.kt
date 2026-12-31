package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.library.LibraryActions
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.LibraryLook
import vn.noteri.feature.library.LibraryScreen
import vn.noteri.feature.library.thumbs.LocalThumbnails
import vn.noteri.feature.library.thumbs.PaperThumbnails
import vn.noteri.feature.library.thumbs.ThumbnailProvider
import vn.noteri.feature.notes.NoteCard
import vn.noteri.feature.notes.NoteHint
import vn.noteri.feature.notes.NoteOps
import vn.noteri.feature.notes.NoteSession
import vn.noteri.feature.notes.NoteText
import java.time.LocalDate

/** v6: every kind of document has its own cover, and the quick note card. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h1300dp-xhdpi")
class P42KindsScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val notes = mapOf("n1" to "Chuẩn bị kiểm tra Lý\n- [x] Đề cương chương 3\n- [ ] Bài tập dao động\n- [ ] Máy tính, pin mới", "n2" to "Hỏi cô bài 7 trang 52")
    private val thumbs = object : ThumbnailProvider {
        @Composable override fun Thumbnail(doc: Doc, modifier: Modifier) {
            if (doc.kind == DocKind.IMAGE) Box(modifier.fillMaxWidth().aspectRatio(1.3f).background(Color(0xFF6E8FA8))) else PaperThumbnails.Thumbnail(doc, modifier)
        }
        override fun note(doc: Doc) = notes[doc.id]?.let(NoteText::lines)
    }
    private val docs = listOf(
        Triple("a", DocKind.NOTEBOOK, "Dao động điều hoà"), Triple("n1", DocKind.NOTE, "Chuẩn bị kiểm tra Lý"), Triple("c", DocKind.PDF, "Đề cương Sinh học"), Triple("d", DocKind.AUDIO, "Bài giảng Sử 28/12"),
        Triple("e", DocKind.TEXT, "Định luật Newton"), Triple("f", DocKind.IMAGE, "Bảng tuần hoàn"), Triple("n2", DocKind.NOTE, "Hỏi cô bài 7"),
    ).mapIndexed { i, (id, k, t) -> Doc(id, null, k, t, Paper(if (k == DocKind.NOTEBOOK) PaperStyle.LINED else PaperStyle.BLANK, colorIndex = when (id) { "n1" -> 5; "n2" -> 4; else -> 0 }), 1 + i, 0, 0, 0, 1_760_000_000_000L - i, 0) }

    private fun shot(name: String, dark: Boolean, list: Boolean = false) {
        rule.setContent { NoteriTheme(dark = dark) { CompositionLocalProvider(LocalThumbnails provides thumbs) {
            LibraryScreen(LibraryData(emptyList(), docs, loaded = true), docs, DocFilter.ALL, 2, {}, {}, {}, {}, LibraryActions({}, {}, {}), bottomPadding = 40.dp, look = LibraryLook(list = list))
        } } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p42_$name.png")
    }
    @Test fun kinds() = shot("1_kinds", false)
    @Test fun kindsDark() = shot("2_kinds_dark", true)
    @Test fun kindsList() = shot("3_kinds_list", false, list = true)

    private fun session(md: String, color: Int) = NoteSession({ _, _, _ -> "x" }, CoroutineScope(Dispatchers.Unconfined)).also { it.open(null, md, color) }
    private fun card(name: String, md: String, color: Int, hint: NoteHint?, reminded: String? = null, dark: Boolean = false): NoteSession {
        val s = session(md, color)
        rule.setContent { NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) { NoteCard(s, NoteOps(onPen = {}.takeIf { md.isEmpty() }, onExpand = {}.takeIf { md.isNotEmpty() }), hint, reminded, focus = false) } } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p42_$name.png")
        return s
    }
    @Test @Config(qualifiers = "w360dp-h460dp-xxhdpi") fun noteEmpty() { card("4_note_empty", "", 5, null) }
    @Test @Config(qualifiers = "w360dp-h460dp-xxhdpi") fun noteHint() {
        val d = LocalDate.of(2027, 1, 1)
        card("5_note_hint", "Nộp bài Văn thứ 6 7h", 3, NoteHint("Nộp bài Văn", d, 420))
        rule.onNodeWithText("Đặt nhắc", substring = true).performClick()
    }
    @Test @Config(qualifiers = "w360dp-h460dp-xxhdpi") fun noteList() { card("6_note_list_dark", notes.getValue("n1"), 6, null, "Đã thêm vào việc: Đề cương", dark = true) }

    @Test fun listsContinueAndEnd() {
        val s = session("- [ ] sữa", 5)
        fun type(t: String) = s.type(androidx.compose.ui.text.input.TextFieldValue(s.value.text + t, androidx.compose.ui.text.TextRange(s.value.text.length + t.length)))
        type("\n"); assertEquals("☐ sữa\n☐ ", s.value.text)
        type("\n"); assertEquals("an empty item ends the list", "☐ sữa\n", s.value.text)
        s.replace(NoteText.toggleField(s.value, 0)); assertEquals("- [x] sữa\n", NoteText.fromField(s.value.text))
        assertEquals("a\n- [ ] b", NoteText.toggle("a\n- [x] b", 1)); assertEquals("a\n- [x] b", NoteText.toggle("a\n- [x] b", 0))
        assertEquals("round trip", "x\n- [ ] y\n- [x] z", NoteText.fromField(NoteText.toField("x\n- [ ] y\n- [x] z")))
    }

    @Test fun onlyLinesWithADayAreOffered() {
        val wed = LocalDate.of(2026, 12, 30); val noon = 12 * 60
        val h = NoteHint.of("Nộp bài Văn thứ 6 lúc 7h", wed, noon)!!
        assertEquals(LocalDate.of(2027, 1, 1), h.date); assertEquals(420, h.time); assertEquals("Nộp bài Văn", h.title)
        assertNull(NoteHint.of("Mua giấy A4 và bút chì", wed, noon)); assertNull(NoteHint.of("mai", wed, noon)); assertNull(NoteHint.of("Đi học hôm qua", wed, noon))
    }
}
