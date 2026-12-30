package vn.noteri.feature.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.library.filtered
import vn.noteri.core.data.library.sortedBy
import vn.noteri.core.data.settings.LibraryPrefs
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize

/** A delete the user can still undo: [stamp] is the repository's deletion time, [name] fills the snackbar. */
@Immutable
data class UndoItem(val stamp: Long, val name: String, val isFolder: Boolean)

class LibraryViewModel(private val repo: LibraryRepository, private val prefs: LibraryPrefs) : ViewModel() {
    val data: StateFlow<LibraryData> = combine(repo.folders, repo.docs) { f, d -> LibraryData(f, d, loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), LibraryData())
    val paperDefault: StateFlow<Paper> = prefs.paper.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), Paper())
    val columns: StateFlow<Int> = prefs.columns.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), prefs.columnsNow)
    val sort: StateFlow<SortMode> = prefs.sort.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), prefs.sortNow)
    val folded: StateFlow<Set<String>> = prefs.folded.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), prefs.foldedNow)
    val list: StateFlow<Boolean> = prefs.list.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), prefs.listNow)
    fun toggleFold(s: LibrarySection) { viewModelScope.launch { prefs.toggleFold(s.key) } }
    fun setList(v: Boolean) { viewModelScope.launch { prefs.setList(v) } }
    val filter = MutableStateFlow(DocFilter.ALL)
    val undo = MutableStateFlow<UndoItem?>(null)

    init { viewModelScope.launch { repo.purgeOlderThan(System.currentTimeMillis() - PURGE_AFTER_MS) } }

    /** "Gần đây": every doc, filtered by chip and ordered by the user's sort option. */
    fun recent(d: LibraryData, f: DocFilter, s: SortMode): List<Doc> = d.docs.filtered(f).sortedBy(s)

    fun setFilter(f: DocFilter) { filter.value = f }
    fun setColumns(n: Int) = viewModelScope.launch { prefs.setColumns(n) }

    fun createPage(paper: Paper, folderId: String?, onCreated: (String) -> Unit) = viewModelScope.launch {
        prefs.setPaper(paper)
        onCreated(repo.createDoc(DocKind.NOTEBOOK, "", paper, folderId).id)
    }

    fun createNote(folderId: String?, onCreated: (String) -> Unit) = viewModelScope.launch {
        val paper = Paper(size = PaperSize.SQUARE, colorIndex = NOTE_COLOR)
        onCreated(repo.createDoc(DocKind.NOTE, "", paper, folderId).id)
    }

    fun createText(folderId: String?, onCreated: (String) -> Unit) = viewModelScope.launch {
        onCreated(repo.createDoc(DocKind.TEXT, "", Paper(), folderId).id)
    }

    /** Colour the next new folder gets by default (cycles through the palette). */
    fun nextFolderColor(): Int = data.value.folders.size % FOLDER_COLORS

    fun createFolder(name: String, parentId: String?, color: Int = nextFolderColor(), icon: Int = 0) = viewModelScope.launch {
        repo.createFolder(name, parentId, color, icon)
    }

    fun rename(doc: Doc, title: String) = viewModelScope.launch { repo.renameDoc(doc.id, title) }
    fun rename(folder: Folder, name: String) = viewModelScope.launch { repo.renameFolder(folder.id, name) }
    fun setPaper(doc: Doc, paper: Paper) = viewModelScope.launch { repo.setPaper(doc.id, paper) }
    fun recolor(folder: Folder, colorIndex: Int) = viewModelScope.launch { repo.recolorFolder(folder.id, colorIndex) }
    fun setIcon(folder: Folder, icon: Int) = viewModelScope.launch { repo.setFolderIcon(folder.id, icon) }
    fun duplicate(doc: Doc) = viewModelScope.launch { repo.duplicate(doc.id) }
    fun move(doc: Doc, folderId: String?) = viewModelScope.launch { repo.moveDoc(doc.id, folderId) }
    fun move(folder: Folder, parentId: String?) = viewModelScope.launch { repo.moveFolder(folder.id, parentId) }
    /** "Chuyển ra ngoài": one level up (parent of the current folder; null = Ngoài cùng). */
    fun moveUp(doc: Doc, onDone: (Folder?) -> Unit = {}) = viewModelScope.launch {
        val parent = data.value.folder(data.value.folder(doc.folderId)?.parentId)
        repo.moveDoc(doc.id, parent?.id)
        onDone(parent)
    }
    fun moveUp(folder: Folder, onDone: (Folder?) -> Unit = {}) = viewModelScope.launch {
        val parent = data.value.folder(data.value.folder(folder.parentId)?.parentId)
        repo.moveFolder(folder.id, parent?.id)
        onDone(parent)
    }
    fun opened(docId: String) = viewModelScope.launch { repo.markOpened(docId, 0) }
    /** A manual drag switches the sort option to "Tự sắp xếp" so the order sticks. */
    fun reorder(ids: List<String>) = viewModelScope.launch { repo.reorderDocs(ids); prefs.setSort(SortMode.MANUAL) }
    /** Folders always show in their manual order, so there is no sort option to switch. */
    fun reorderFolders(ids: List<String>) = viewModelScope.launch { repo.reorderFolders(ids) }
    fun moveFolder(id: String, into: String) = viewModelScope.launch { repo.moveFolder(id, into) }
    fun moveDoc(docId: String, folderId: String) = viewModelScope.launch { repo.moveDoc(docId, folderId) }

    fun delete(doc: Doc, name: String) = viewModelScope.launch { undo.value = UndoItem(repo.trashDoc(doc.id), name, false) }
    fun delete(folder: Folder) = viewModelScope.launch { undo.value = UndoItem(repo.trashFolder(folder.id), folder.name, true) }
    fun undoDelete() = viewModelScope.launch { undo.value?.let { repo.restore(it.stamp) }; undo.value = null }
    fun dismissUndo() { undo.value = null }

    companion object {
        private const val STOP_MS = 5_000L
        private const val PURGE_AFTER_MS = 86_400_000L
        private const val NOTE_COLOR = 5
        private const val FOLDER_COLORS = 8
        fun factory(c: AppContainer) = viewModelFactory { initializer { LibraryViewModel(c.library, c.libraryPrefs) } }
    }
}
