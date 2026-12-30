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

/** Saves a quick capture as a one-page notebook in the "Ghi nhanh" folder (created on first use). */
class CaptureStore(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    private val pages: PageStore,
    private val folderName: String,
) {
    suspend fun folderId(): String = folderLock.withLock {
        db.folders().live().firstOrNull { it.parentId == null && it.name == folderName }?.id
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
        /** Process-wide: two captures opened back to back must not both create the "Ghi nhanh" folder. */
        private val folderLock = Mutex()
        val PAPER = Paper(PaperStyle.LINED, PaperSize.A5)
    }
}
