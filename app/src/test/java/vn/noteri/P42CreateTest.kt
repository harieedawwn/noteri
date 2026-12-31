package vn.noteri

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorViewModel
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.doc.PageFlow
import vn.noteri.feature.editor.undo.AddPage
import vn.noteri.feature.editor.undo.AddStrokes
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.library.paperStyles
import vn.noteri.feature.library.restyled

/** Joined pages (when one appears, when a blank tail is dropped, nothing lost), and the paper rules of the new-page setup. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P42CreateTest {
    private fun stroke(id: Long, y: Float) = InkStroke(id, InkTool.PEN, 0xFF112233.toInt(), 2f,
        FloatArray(InkStroke.STRIDE * 3) { i -> when (i % InkStroke.STRIDE) { 0 -> 100f + i; 1 -> y; 2 -> i.toFloat(); 3 -> 0.5f; else -> -1f } })

    // ---- the rule ----

    @Test fun theNextPageComesWhenTheLastOneFillsUpOrIsScrolledPast() {
        val h = 842f
        assertFalse("nothing written", PageFlow.needsNext(0f, h, atEnd = false))
        assertFalse("an empty page never makes another", PageFlow.needsNext(0f, h, atEnd = true))
        assertFalse("still in the upper part", PageFlow.needsNext(h * 0.4f, h, atEnd = false))
        assertTrue("lower part", PageFlow.needsNext(h * 0.7f, h, atEnd = false))
        assertTrue("a few lines, but the reader went past the end", PageFlow.needsNext(h * 0.1f, h, atEnd = true))
    }

    @Test fun longPagesAndAnswerSheetsDoNotFlow() {
        assertTrue(PageFlow.flows(Paper(PaperStyle.LINED)))
        assertTrue("an essay goes on over the page", PageFlow.flows(Paper(PaperStyle.EXAM_THPT)))
        assertFalse(PageFlow.flows(Paper(PaperStyle.ANSWERS_THPT)))
        assertFalse(PageFlow.flows(Paper(PaperStyle.LINED, PaperSize.INFINITE)))
    }

    @Test fun onlyTheBlankTailIsLeftOut() {
        assertEquals(1, PageFlow.kept(3) { true })
        assertEquals(3, PageFlow.kept(4) { it == 3 || it == 1 })
        assertEquals(2, PageFlow.kept(2) { false })
    }

    // ---- the document ----

    @Test fun aReadyPageIsNoEditAndCountsOnceWrittenOn() {
        val d = InkDocument(listOf(PageInk(listOf(stroke(1, 700f)))))
        val shift = d.shiftVersion
        d.appendNext()
        assertEquals(2, d.pageCount); assertEquals(1, d.keptCount)
        assertEquals("not an edit", 0L, d.changeCount); assertTrue(d.dirty.isEmpty())
        assertEquals("no other page moved", shift, d.shiftVersion)
        d.add(1, listOf(stroke(2, 40f)))
        assertEquals(2, d.keptCount)
        d.remove(1, setOf(2L))
        assertEquals("emptied again", 1, d.keptCount)
    }

    @Test fun blankPagesTheUserAddedStay() {
        val d = InkDocument(listOf(PageInk(emptyList())))
        val u = UndoStack(d)
        u.push(AddPage(1)); u.push(AddPage(2)); d.appendNext()
        assertEquals(3, d.keptCount)
    }

    @Test fun undoAndRedoWalkThroughReadyPages() {
        val d = InkDocument(listOf(PageInk(emptyList())))
        val u = UndoStack(d)
        u.push(AddStrokes(0, listOf(stroke(1, 700f)))); d.appendNext()
        u.push(AddStrokes(1, listOf(stroke(2, 700f)))); d.appendNext()
        u.push(AddPage(2)); u.push(AddStrokes(2, listOf(stroke(3, 100f)))); u.push(DeletePage(1))
        assertEquals(listOf(1L), d.strokes(0).map { it.id }); assertEquals(listOf(3L), d.strokes(1).map { it.id })
        repeat(5) { u.undo() }
        assertEquals(1, d.keptCount); assertEquals(0, d.strokeCount())
        d.appendNext()
        repeat(5) { u.redo() }
        assertEquals(listOf(1L), d.strokes(0).map { it.id }); assertEquals(listOf(3L), d.strokes(1).map { it.id })
        assertEquals(2, d.keptCount)
        u.undo()
        assertEquals("the page that came back has its ink", listOf(2L), d.strokes(1).map { it.id })
    }

    // ---- the editor, down to the files ----

    private fun app() = ApplicationProvider.getApplicationContext<App>()
    /** The test runs on the main thread: let it work off what the file and database threads hand back. */
    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!ok()) { assertTrue("timed out: $what", System.currentTimeMillis() < end); Thread.sleep(10); shadowOf(Looper.getMainLooper()).idle() }
    }
    private fun open(id: String): EditorViewModel {
        val vm = EditorViewModel(app().container, id, 0)
        until("open") { !vm.ui.value.loading }
        return vm
    }
    private fun saved(id: String, pages: Int, vararg ink: Int) {
        val c = app().container
        until("saved $pages pages") { runBlocking { c.library.getDoc(id)!!.pageCount == pages && ink.withIndex().all { (i, n) -> c.pages.read(id, i).strokes.size == n } } }
    }

    /** v6 P40: text is on disk while it is still being typed; the session is one undo step; an emptied one leaves nothing. */
    @Test fun typingOnThePageReachesTheFilesBeforeItEnds() {
        val c = app().container
        val id = runBlocking { c.library.createDoc(DocKind.NOTEBOOK, "", Paper(PaperStyle.LINED)).id }
        val vm = open(id)
        fun onDisk() = runBlocking { c.pages.readObjectBytes(id, 1)[0] }?.let { vn.noteri.feature.editor.objects.ObjectCodec.decode(it).objects }.orEmpty().filterIsInstance<vn.noteri.feature.editor.objects.TextBox>().map { it.text }
        vm.requestSticky(0, 200f, 200f); vm.typed("Mua"); vm.typed("Mua sữa")
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(EditorViewModel.AUTOSAVE_MS + 100))
        until("draft written") { onDisk() == listOf("Mua sữa") }
        assertTrue("still typing", vm.text.typing.active); assertTrue(!vm.ui.value.canUndo)
        vm.typed("Mua sữa tươi"); vm.selectTool("pen"); vm.save()
        until("final text written") { onDisk() == listOf("Mua sữa tươi") }
        vm.undo(); assertTrue(vm.document!!.objects(0).isEmpty()); assertTrue("one step", !vm.ui.value.canUndo)
        vm.save(); until("undone on disk") { onDisk().isEmpty() }
        vm.requestText(0, 0L, 100f, 100f); vm.typed("x"); vm.save(); until("draft again") { onDisk() == listOf("x") }
        vm.typed(""); vm.typingDone(); vm.save(); until("gone again") { onDisk().isEmpty() }
        assertTrue(!vm.ui.value.canUndo)
    }

    @Test fun writingDownThePageKeepsOneReadyAndSavesOnlyWhatIsWritten() {
        val c = app().container
        val id = runBlocking { c.library.createDoc(DocKind.NOTEBOOK, "", Paper(PaperStyle.LINED)).id }
        val vm = open(id)
        vm.commit(0, stroke(1, 100f))
        assertEquals("the upper part changes nothing", 1, vm.document!!.pageCount)
        vm.commit(0, stroke(2, 700f)); vm.save()
        assertEquals(2, vm.document!!.pageCount); assertEquals(1, vm.ui.value.pageCount)
        assertEquals(1, vm.exportSource()!!.pageCount)
        saved(id, 1, 2)
        vm.commit(1, stroke(3, 100f)); vm.save()
        assertEquals(2, vm.ui.value.pageCount)
        saved(id, 2, 2, 1)
        // Undo empties page 2: it leaves the note. Redo brings page and ink back, also on disk.
        vm.undo(); vm.save()
        saved(id, 1, 2, 0)
        vm.redo(); vm.save()
        saved(id, 2, 2, 1)
        assertEquals(1, open(id).document!!.strokes(1).size)
    }

    @Test fun theLongPageStillGrowsAndNeverGetsASecond() {
        val c = app().container
        val paper = Paper(PaperStyle.LINED, PaperSize.INFINITE)
        val id = runBlocking { c.library.createDoc(DocKind.NOTEBOOK, "", paper).id }
        val vm = open(id)
        vm.commit(0, stroke(1, 3000f)); vm.reachedEnd()
        assertEquals(1, vm.document!!.pageCount)
        val l = PageLayout(paper, 1); val before = l.height(0)
        assertTrue(l.growTo(0, 3000f, 900f)); assertTrue(l.height(0) > before)
    }

    @Test fun scrollingPastTheEndIsNotAnEdit() {
        val c = app().container
        val id = runBlocking { c.library.createDoc(DocKind.NOTEBOOK, "", Paper()).id }
        val vm = open(id)
        vm.reachedEnd()
        assertEquals("an empty note stays one page", 1, vm.document!!.pageCount)
        vm.commit(0, stroke(1, 60f))
        val edits = vm.document!!.changeCount
        vm.reachedEnd(); vm.reachedEnd()
        assertEquals("one ready page at most", 2, vm.document!!.pageCount); assertEquals(edits, vm.document!!.changeCount)
    }

    @Test fun addingAPageWhileOnTheReadyOneGoesAfterIt() {
        val c = app().container
        val id = runBlocking { c.library.createDoc(DocKind.NOTEBOOK, "", Paper()).id }
        val vm = open(id)
        vm.commit(0, stroke(1, 700f)); vm.addPage()
        assertEquals("the ready page is behind the new one", 2, vm.ui.value.pageCount); assertEquals(1, vm.ui.value.scrollTo.second)
        vm.undo(); vm.visiblePage(1); vm.addPage()
        assertEquals(2, vm.ui.value.scrollTo.second); assertEquals(3, vm.ui.value.pageCount)
    }

    // ---- the setup ----

    @Test fun aFormBringsItsOwnSizeAndThePlainPaperGetsItsBack() {
        val plain = Paper(PaperStyle.LINED, PaperSize.INFINITE, 2, PaperDensity.TIGHT)
        val exam = restyled(plain, PaperStyle.EXAM_THPT, plain)
        assertEquals(PaperSize.A4, exam.size); assertEquals(2, exam.colorIndex)
        assertEquals(plain.copy(style = PaperStyle.OLY), restyled(exam, PaperStyle.OLY, plain))
    }

    @Test fun anExistingLongPageIsNeverOfferedAFormThatWouldCutIt() {
        assertFalse(paperStyles(Paper(size = PaperSize.INFINITE), sizeFree = false).any { it.form })
        assertTrue(paperStyles(Paper(size = PaperSize.INFINITE), sizeFree = true).any { it.form })
        assertTrue(paperStyles(Paper(), sizeFree = false).any { it.form })
    }

    @Test fun choosingHowPagesFollowKeepsTheRest() {
        val p = Paper(PaperStyle.GRID, PaperSize.A5, 3)
        assertEquals("already separate pages", p, p.withPages(false))
        assertEquals(p.copy(size = PaperSize.INFINITE), p.withPages(true))
        assertEquals(PaperSize.A4, p.withPages(true).withPages(false).size)
        assertFalse(Paper(PaperStyle.EXAM_THPT).withPages(true).style.form)
    }

    @Test fun theChosenPaperIsRememberedLongPagesIncluded() = runBlocking {
        val prefs = app().container.libraryPrefs
        val long = Paper(PaperStyle.OLY, PaperSize.INFINITE, 4, PaperDensity.LOOSE)
        prefs.setPaper(long); assertEquals(long, prefs.paper.first()); assertEquals(long, prefs.paperNow)
        prefs.setPaper(Paper(PaperStyle.CORNELL, PaperSize.A5)); assertEquals(PaperSize.A5, prefs.paper.first().size)
    }
}
