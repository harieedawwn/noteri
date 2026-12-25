package vn.noteri.feature.text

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
