package vn.noteri

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.library.LinkIndex
import vn.noteri.core.data.library.NoteLink
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.ContentsEntry
import vn.noteri.feature.editor.PageMarks
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.doc.PageInk
import vn.noteri.feature.editor.objects.LinkObj
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.links.WikiLinks
import vn.noteri.feature.text.TextPatches
import vn.noteri.nav.Route
import vn.noteri.nav.linkTrail
import java.nio.file.Files

/** v6: contents, page marks and links between notes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P41LinksTest {
    private val doc = InkDocument(List(4) { PageInk(emptyList()) })
    private val undo = UndoStack(doc)
    private val marks = PageMarks({ doc }, undo::push)
    private fun note(id: String, title: String, at: Long = 0) = Doc(id, null, DocKind.NOTEBOOK, title, Paper(), 1, 0, 0, 0, at, 0)

    @Test fun namingAPageMarksItAndUndoTakesItBack() {
        marks.toggle(0); marks.rename(2, "  Chương 2 ")
        assertEquals(listOf(ContentsEntry(0, ""), ContentsEntry(2, "Chương 2")), marks.contents())
        marks.rename(2, "Chương 2")
        undo.undo()
        assertEquals("the same name is no second step", listOf(ContentsEntry(0, "")), marks.contents())
        undo.redo(); marks.toggle(0)
        assertEquals(listOf(ContentsEntry(2, "Chương 2")), marks.contents())
    }

    @Test fun marksMoveWithTheirPage() {
        marks.rename(2, "Dao động"); undo.push(DeletePage(0))
        assertEquals(listOf(ContentsEntry(1, "Dao động")), marks.contents())
        undo.push(DeletePage(1)); assertTrue(marks.contents().isEmpty())
        undo.undo(); undo.undo()
        assertEquals(listOf(ContentsEntry(2, "Dao động")), marks.contents())
    }

    @Test fun marksAndLinksSurviveTheFile() {
        marks.rename(1, "Ôn tập"); marks.addLink(1, 200f, 200f, "n1", "Este và lipit")
        val back = ObjectCodec.decode(ObjectCodec.encode(doc.objects(1)))
        assertEquals(0, back.dropped); assertEquals(doc.objects(1), back.objects)
        assertEquals(setOf(NoteLink("n1", "Este và lipit")), marks.links())
    }

    @Test fun linksDoNotStackAndStayInThePage() {
        repeat(3) { marks.addLink(0, PageLayout.PAGE_W / 2, 300f, "n$it", "Một tên ghi chú dài hơn chiều rộng của nhãn rất nhiều lần") }
        val l = doc.objects(0).filterIsInstance<LinkObj>()
        assertEquals(3, l.map { it.frame.y }.toSet().size)
        for (o in l) { assertTrue(o.frame.x >= 0f); assertTrue(o.frame.x + o.frame.w <= PageLayout.PAGE_W) }
    }

    @Test fun aNameFindsItsNoteAlsoAfterARename() {
        val docs = listOf(note("a", "Sóng cơ (mới)", 5), note("b", "Tây Tiến", 1), note("c", "tây tiến", 9))
        val known = listOf(NoteLink("a", "Sóng cơ"), NoteLink("gone", "Tây Tiến"))
        assertEquals("a", WikiLinks.resolve("Sóng cơ", known, docs) { it.title }?.id)
        assertEquals("a deleted note falls back to the newest of that name", "c", WikiLinks.resolve("Tây Tiến", known, docs) { it.title }?.id)
        assertNull(WikiLinks.resolve("Không có", known, docs) { it.title })
    }

    @Test fun textLinksAreReadLikeTheyAreWritten() {
        assertEquals("[[Bài 1 a]]", WikiLinks.wrap("Bài [1]\na"))
        assertEquals(setOf("Sóng cơ", "A_b_ *c*"), WikiLinks.names("Xem [[Sóng cơ]] và **đậm** [[A_b_ *c*]]\n```\n[[mã]]\n```\n[[]] [[hở"))
        val p = TextPatches.link("Xem thêm", 8, 8, "[[X]]")
        assertEquals(" [[X]]", p.text); assertEquals(14, p.selStart)
        assertEquals("[[X]]", TextPatches.link("", 0, 0, "[[X]]").text)
    }

    @Test fun backlinksComeFromTheIndex() = runBlocking {
        val files = DocFiles(Files.createTempDirectory("links").toFile()); val index = LinkIndex(files)
        index.write("a", listOf(NoteLink("t", "Đích"), NoteLink("t", "Đích"))); index.write("b", listOf(NoteLink("x", "Khác")))
        val docs = listOf(note("a", "A"), note("b", "B"), note("t", "Đích"))
        assertEquals(listOf("a"), index.backlinks("t", docs).map { it.id })
        assertEquals(1, index.read("a").size)
        index.write("a", emptyList()); assertTrue(index.backlinks("t", docs).isEmpty())
    }

    @Test fun theTrailRemembersEveryOpenNote() {
        assertEquals(listOf("a"), linkTrail(Route.Editor("a")))
        assertEquals(listOf("a", "b", "c"), linkTrail(Route.Editor("c", from = "a,b")))
    }
}
