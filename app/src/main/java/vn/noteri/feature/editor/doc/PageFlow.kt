package vn.noteri.feature.editor.doc

import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

/**
 * "Nối trang": a notebook works like a PDF whose next page is always ready. When the last page fills up (or the reader scrolls past it)
 * one blank page is put below it. That page is not part of the note until something is on it: [kept] leaves it out of the page
 * counter, the save and the export. "Một trang dài" ([PaperSize.INFINITE]) grows its single page instead and never comes here.
 */
object PageFlow {
    /** The next page appears once the writing passes this much of the last one. */
    const val NEXT_AT = 0.6f

    /** Forms that go on over the page; the others (answer sheets) are one sheet each. */
    private val LONG_FORMS = setOf(PaperStyle.EXAM_THPT, PaperStyle.EXAM_CLASS, PaperStyle.IELTS_TASK1, PaperStyle.IELTS_TASK2)

    fun flows(paper: Paper): Boolean = paper.size != PaperSize.INFINITE && (!paper.style.form || paper.style in LONG_FORMS)

    /** [bottom] = lowest point of what is on the last page, 0 when it is empty; [atEnd] = the reader scrolled to the end of it. */
    fun needsNext(bottom: Float, pageHeight: Float, atEnd: Boolean): Boolean = bottom > 0f && (atEnd || bottom >= pageHeight * NEXT_AT)

    /** Pages that belong to the note: all of them without the blank ones at the end that nobody asked for. Never less than one. */
    inline fun kept(count: Int, blankTail: (Int) -> Boolean): Int {
        var n = count
        while (n > 1 && blankTail(n - 1)) n--
        return n
    }
}
