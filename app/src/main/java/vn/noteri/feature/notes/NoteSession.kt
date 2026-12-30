package vn.noteri.feature.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One open note: its text, colour and saving. Nothing has to be confirmed; [next] starts another note at once. */
class NoteSession(private val save: suspend (id: String?, md: String, color: Int) -> String?, private val scope: CoroutineScope) {
    var id by mutableStateOf<String?>(null); private set
    var value by mutableStateOf(TextFieldValue("")); private set
    var color by mutableIntStateOf(DEFAULT_COLOR); private set
    private var dirty = false
    private var job: Job? = null
    private val lock = Mutex()

    fun open(id: String?, md: String, color: Int) {
        this.id = id; this.color = color
        val t = NoteText.toField(md)
        value = TextFieldValue(t, TextRange(t.length)); dirty = false
    }

    fun type(v: TextFieldValue) { val n = NoteText.typed(value, v); val changed = n.text != value.text; value = n; if (changed) touched() }
    fun replace(v: TextFieldValue) { val changed = v.text != value.text; value = v; if (changed) touched() }
    fun paint(c: Int) { if (c != color) { color = c; if (value.text.isNotBlank()) touched() } }

    private fun touched() { dirty = true; job?.cancel(); job = scope.launch { delay(AUTOSAVE_MS); saveNow() } }

    /** One save at a time: closing and the autosave may both ask, and two first saves would make two notes. */
    suspend fun saveNow() = lock.withLock {
        if (!dirty) return@withLock
        dirty = false
        id = save(id, NoteText.fromField(value.text).trimEnd(), color)
    }

    suspend fun next() { saveNow(); open(null, "", color) }

    companion object {
        const val AUTOSAVE_MS = 700L
        /** The yellow of PaperColors. */
        const val DEFAULT_COLOR = 5
    }
}
