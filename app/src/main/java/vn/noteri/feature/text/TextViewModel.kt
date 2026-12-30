package vn.noteri.feature.text

import vn.noteri.feature.links.WikiLinks
import vn.noteri.core.model.Doc
import vn.noteri.core.data.library.NoteLink
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.feature.editor.SaveQueue

@Immutable
data class TextUi(
    val loading: Boolean = true,
    /** The file is there but cannot be read: nothing is shown and nothing is ever saved over it. */
    val failed: Boolean = false,
    val title: String = "", val createdAt: Long = 0,
    val canUndo: Boolean = false, val canRedo: Boolean = false,
    /** Counts failed saves; the screen shows "Không lưu được" each time it grows. */
    val saveError: Int = 0,
)

/** Owns one open text document: its text while the screen lives, undo steps, autosave. Same saving rules as the page editor. */
class TextViewModel(private val c: AppContainer, private val docId: String) : ViewModel() {
    private val _ui = MutableStateFlow(TextUi())
    val ui: StateFlow<TextUi> = _ui
    val history = TextHistory()
    /** What the editor shows right now; the view puts its own buffer here. */
    var text: CharSequence = ""
    /** "Gõ lại": what was typed per section, kept while the document is open. */
    val recalled = mutableStateMapOf<String, String>()

    private var dirty = false
    private var rowStale = false
    private var saveJob: Job? = null
    private val queue = SaveQueue()

    init {
        viewModelScope.launch {
            val doc = c.library.getDoc(docId) ?: return@launch _ui.update { it.copy(loading = false, failed = true) }
            val read = runCatching { c.texts.read(docId) }
            text = read.getOrDefault("")
            _ui.update { it.copy(loading = false, failed = read.isFailure, title = doc.title, createdAt = doc.createdAt) }
            c.library.markOpened(docId, 0)
        }
    }

    fun edited() {
        dirty = true
        _ui.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }
        saveJob?.cancel()
        saveJob = viewModelScope.launch { delay(AUTOSAVE_MS); save() }
    }

    private val _openDoc = kotlinx.coroutines.channels.Channel<String?>(kotlinx.coroutines.channels.Channel.CONFLATED)
    /** Notes to open because their link was tapped; null = no such note. */
    val openDoc: kotlinx.coroutines.flow.Flow<String?> = _openDoc.receiveAsFlow()
    /** Links made here by picking a note, before the next save writes them down. */
    private val picked = ArrayList<NoteLink>()

    suspend fun linkable() = c.library.docs.first().filter { it.id != docId && it.deletedAt == null }.sortedByDescending { it.updatedAt }
    suspend fun backlinks() = c.links.backlinks(docId, linkable())
    fun openLink(name: String) {
        save()
        viewModelScope.launch { _openDoc.send(WikiLinks.resolve(name, picked + c.links.read(docId), linkable(), ::nameOf)?.id) }
    }
    fun openId(id: String) { save(); _openDoc.trySend(id) }
    fun pick(doc: Doc, title: String): String { picked += NoteLink(doc.id, WikiLinks.clean(title)); return WikiLinks.wrap(title) }
    private fun nameOf(d: Doc) = d.title.ifBlank { c.context.getString(vn.noteri.R.string.untitled_stamp, vn.noteri.feature.library.untitledStamp(d.createdAt)) }

    private suspend fun writeLinks(text: String) {
        val names = WikiLinks.names(text)
        if (names.isEmpty()) return c.links.write(docId, emptyList())
        val known = picked + c.links.read(docId); val docs = linkable()
        // A note that is gone keeps its line: it may come back out of the bin.
        c.links.write(docId, names.mapNotNull { n -> WikiLinks.resolve(n, known, docs, ::nameOf)?.let { NoteLink(it.id, n) } ?: known.firstOrNull { it.title == n } })
    }

    fun rename(title: String) {
        val clean = title.trim().ifEmpty { return }
        _ui.update { it.copy(title = clean) }
        viewModelScope.launch { c.library.renameDoc(docId, clean) }
    }

    /**
     * Writes the text now, in the app scope so leaving never drops a word. [row] also updates the library (order, cover,
     * search, name of an untitled text); autosave leaves that for later so the library does not work while typing.
     */
    fun save(row: Boolean = false) {
        if (_ui.value.loading || _ui.value.failed || !dirty && !(row && rowStale)) return
        val wrote = dirty; val now = text.toString()
        dirty = false; rowStale = !row
        c.appScope.launch { queue.run {
            try {
                if (wrote) c.texts.write(docId, now)
                if (row) runCatching { writeLinks(now) }
                if (row) {
                    if (c.library.getDoc(docId)?.title?.isBlank() == true) TextStore.titleOf(now)?.let { t -> c.library.renameDoc(docId, t); _ui.update { it.copy(title = t) } }
                    c.library.savedPages(docId, 1)
                    runCatching { c.texts.syncIndex() }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) {
                dirty = true; rowStale = true
                _ui.update { it.copy(saveError = it.saveError + 1) }
            }
        } }
    }

    override fun onCleared() = save(row = true)

    companion object {
        const val AUTOSAVE_MS = 1000L
        fun factory(c: AppContainer, docId: String) = viewModelFactory { initializer { TextViewModel(c, docId) } }
    }
}
