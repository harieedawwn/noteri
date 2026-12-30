package vn.noteri.core.data.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.model.Doc
import java.io.File

/** A link to note [id], shown as [title] (its name when the link was made). */
data class NoteLink(val id: String, val title: String)

/**
 * Which notes a note links to: `docs/<id>/links.txt`, one `id<tab>title` per line. "Nhắc tới ghi chú này" reads it without
 * opening a page, and a `[[name]]` in a text still finds its note after that note was renamed.
 */
class LinkIndex(private val files: DocFiles) {
    private fun file(docId: String) = File(files.dir(docId), NAME)

    fun write(docId: String, links: Collection<NoteLink>) {
        val f = file(docId)
        if (links.isEmpty()) { f.delete(); return }
        val text = links.toSet().joinToString("\n") { it.id + "\t" + it.title }
        if (f.exists() && runCatching { f.readText() }.getOrNull() == text) return
        files.writeAtomic(f, text.toByteArray())
    }

    fun read(docId: String): List<NoteLink> = runCatching {
        file(docId).takeIf { it.exists() }?.readLines()?.mapNotNull { l -> l.split('\t', limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() }?.let { NoteLink(it[0], it[1]) } }
    }.getOrNull().orEmpty()

    /** The notes among [docs] that link to [docId], newest first. */
    suspend fun backlinks(docId: String, docs: List<Doc>): List<Doc> = withContext(Dispatchers.IO) {
        docs.filter { d -> d.id != docId && read(d.id).any { it.id == docId } }.sortedByDescending { it.updatedAt }
    }

    private companion object { const val NAME = "links.txt" }
}
