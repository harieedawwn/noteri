package vn.noteri.feature.capture

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

/** Saves a quick capture as a one-page notebook in the "Note" folder (created on first use). */
class CaptureStore(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    private val pages: PageStore,
    private val folderName: String,
) {
    suspend fun folderId(): String = folderLock.withLock {
        val roots = db.folders().live().filter { it.parentId == null }
        roots.firstOrNull { it.name == folderName }?.id
            // A folder made under an earlier name keeps its notes and takes the new one.
            ?: roots.firstOrNull { it.name in OLD_NAMES }?.also { library.renameFolder(it.id, folderName) }?.id
            ?: library.createFolder(folderName, null, colorIndex = 2).id
    }

    /** Creates the notebook the first time ([existing] null) and overwrites its page afterwards. Returns the doc id. */
    suspend fun save(existing: String?, ink: PageInk, folder: suspend () -> String? = ::folderId): String {
        val id = existing ?: library.createDoc(DocKind.NOTEBOOK, "", PAPER, folder()).id
        pages.write(id, 0, ink, erased = ink.isEmpty)
        library.savedPages(id, 1)
        return id
    }

    companion object {
        /** Process-wide: two captures opened back to back must not both create the "Note" folder. */
        private val folderLock = Mutex()
        private val OLD_NAMES = setOf("Ghi nhanh")
        val PAPER = Paper(PaperStyle.LINED, PaperSize.A5)
    }
}
