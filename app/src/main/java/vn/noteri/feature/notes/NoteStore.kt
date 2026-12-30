package vn.noteri.feature.notes

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.first
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.feature.text.TextStore

/** A typed note as covers and widgets show it. [color] indexes PaperColors. */
@Immutable
data class NoteBrief(val id: String, val lines: List<NoteLine>, val color: Int, val updatedAt: Long)

/** Quick notes: `DocKind.NOTE` with a `text.md`. Notes without one are the older drawn notes and open as a page. */
class NoteStore(private val texts: TextStore, private val library: LibraryRepository) {
    fun isTyped(id: String): Boolean = texts.file(id).exists()

    suspend fun read(id: String): String = texts.read(id)

    /** Small file, read once per change: covers may call this while composing so a card never appears empty first. */
    fun readNow(id: String): String = runCatching { texts.file(id).takeIf { it.length() < NOW_MAX }?.readText() }.getOrNull().orEmpty()

    /** Creates the note on the first save; later saves update it. Its name is its first line. Null = nothing worth keeping. */
    suspend fun save(existing: String?, md: String, color: Int, folderId: suspend () -> String?): String? {
        if (md.isBlank()) { existing?.let { library.trashDoc(it) }; return null }
        val title = NoteText.lines(md).firstOrNull { it.text.isNotBlank() }?.text?.trim()?.take(TITLE_MAX).orEmpty()
        val paper = Paper(size = PaperSize.SQUARE, colorIndex = color)
        val id = existing ?: library.createDoc(DocKind.NOTE, title, paper, folderId()).id
        texts.write(id, md)
        library.getDoc(id)?.let { if (it.paper.colorIndex != color) library.setPaper(id, it.paper.copy(colorIndex = color)) }
        // Also stamps the row, so covers and widgets follow the new text.
        library.renameDoc(id, title)
        return id
    }

    suspend fun toggle(id: String, line: Int) {
        val d = library.getDoc(id) ?: return
        texts.write(id, NoteText.toggle(texts.read(id), line)); library.renameDoc(id, d.title)
    }

    suspend fun brief(d: Doc): NoteBrief? = if (d.kind != DocKind.NOTE || !isTyped(d.id)) null else NoteBrief(d.id, NoteText.lines(read(d.id).trim()), d.paper.colorIndex, d.updatedAt)

    suspend fun latest(max: Int): List<NoteBrief> = library.docs.first().filter { it.kind == DocKind.NOTE && it.deletedAt == null }
        .sortedByDescending { it.updatedAt }.asSequence().filter { isTyped(it.id) }.take(max).toList().mapNotNull { brief(it) }

    private companion object { const val TITLE_MAX = 80; const val NOW_MAX = 64 * 1024L }
}
