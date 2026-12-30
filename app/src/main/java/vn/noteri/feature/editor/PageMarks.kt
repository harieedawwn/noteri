package vn.noteri.feature.editor

import vn.noteri.core.data.library.NoteLink
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.LinkObj
import vn.noteri.feature.editor.objects.PageMark
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.select.Change
import vn.noteri.feature.editor.select.EditItems
import vn.noteri.feature.editor.undo.Command

/** One line of the contents: a marked page. */
data class ContentsEntry(val page: Int, val title: String)

/** Page marks and links of the open document, as undoable edits. */
class PageMarks(private val doc: () -> InkDocument?, private val push: (Command) -> Unit) {
    fun mark(page: Int): PageMark? = doc()?.takeIf { page in 0 until it.pageCount }?.objects(page)?.firstNotNullOfOrNull { it as? PageMark }

    fun contents(): List<ContentsEntry> = doc()?.let { d -> (0 until d.pageCount).mapNotNull { p -> mark(p)?.let { ContentsEntry(p, it.title) } } }.orEmpty()

    fun toggle(page: Int) {
        val d = doc() ?: return
        val old = mark(page)
        push(EditItems(page, objects = listOf(if (old != null) Change<PageObject>(old, null) else Change<PageObject>(null, PageMark(d.newId())))))
    }

    /** Names the page; a page that was not marked gets its mark. */
    fun rename(page: Int, title: String) {
        val d = doc() ?: return
        val old = mark(page); val t = title.trim()
        if (old?.title == t) return
        push(EditItems(page, objects = listOf(Change<PageObject>(old, old?.copy(title = t) ?: PageMark(d.newId(), t)))))
    }

    /** Puts a link label at ([x],[y]) of [page], a little lower when one is already there; returns its id. */
    fun addLink(page: Int, x: Float, y: Float, docId: String, title: String): Long? {
        val d = doc() ?: return null
        var at = y
        while (d.objects(page).any { it is LinkObj && it.frame.contains(x, at) }) at += LinkObj.H * 1.4f
        val link = LinkObj.create(d.newId(), x, at, docId, title)
        push(EditItems(page, objects = listOf(Change<PageObject>(null, link))))
        return link.id
    }

    fun links(): Set<NoteLink> = doc()?.let { d -> (0 until d.pageCount).flatMapTo(LinkedHashSet()) { p -> d.objects(p).mapNotNull { (it as? LinkObj)?.let { l -> NoteLink(l.docId, l.title) } } } }.orEmpty()
}
