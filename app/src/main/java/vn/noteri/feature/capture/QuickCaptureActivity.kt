package vn.noteri.feature.capture

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.model.DocKind
import vn.noteri.feature.notes.NoteCard
import vn.noteri.feature.notes.NoteHint
import vn.noteri.feature.notes.NoteOps
import vn.noteri.feature.notes.NoteSession
import vn.noteri.feature.notes.NoteText
import vn.noteri.widget.WidgetTheme
import vn.noteri.widget.container
import java.time.LocalDate
import java.time.LocalTime

/**
 * "Ghi nhanh": a translucent card over whatever is on screen, typed (default) or drawn with the pen. Outside the app it runs in
 * its own task, so the full app is not launched, and notes land in the "Ghi nhanh" folder. It opens the way it was last used.
 */
class QuickCaptureActivity : ComponentActivity() {
    private lateinit var ink: CaptureSession
    private lateinit var note: NoteSession
    private val prefs by lazy { getSharedPreferences("quick_note", Context.MODE_PRIVATE) }
    private var pen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val c = container
        val store = CaptureStore(c.db, c.library, c.pages, getString(R.string.capture_folder))
        val given = intent.getStringExtra(QuickCapture.EXTRA_FOLDER)
        // Outside the app a note has no place yet; inside it belongs to the folder being looked at.
        val folder: suspend () -> String? = { if (given != null) given.ifEmpty { null } else store.folderId() }
        ink = CaptureSession({ id, page -> store.save(id, page, folder) }, lifecycleScope)
        note = NoteSession({ id, md, color -> c.notes.save(id, md, color, folder) }, lifecycleScope)
        val open = savedInstanceState?.getString(KEY_ID) ?: intent.getStringExtra(QuickCapture.EXTRA_DOC)
        if (open != null) lifecycleScope.launch { note.open(open, c.notes.read(open), c.library.getDoc(open)?.paper?.colorIndex ?: NoteSession.DEFAULT_COLOR) }
        else { note.open(null, "", prefs.getInt(KEY_COLOR, NoteSession.DEFAULT_COLOR)); pen = savedInstanceState?.getBoolean(KEY_PEN) ?: prefs.getBoolean(KEY_PEN, false) }
        setContent { WidgetTheme(this) { if (pen) Drawn() else Typed(canDraw = open == null) } }
    }

    @androidx.compose.runtime.Composable
    private fun Drawn() {
        val set by container.inkPrefs.flow.collectAsState(InkSettings())
        CaptureScreen(ink, set, onDone = ::finishCapture, onKeyboard = { mode(false) })
    }

    @androidx.compose.runtime.Composable
    private fun Typed(canDraw: Boolean) {
        var hint by remember { mutableStateOf<NoteHint?>(null) }
        var done by remember { mutableStateOf<Pair<String, String>?>(null) }   // line, what was added
        val line = NoteText.current(note.value)
        val res = LocalResources.current
        LaunchedEffect(line) {
            delay(HINT_WAIT_MS)
            val now = LocalTime.now()
            hint = if (done?.first == line) null else NoteHint.of(line, LocalDate.now(), now.hour * 60 + now.minute)
        }
        val ops = NoteOps(
            onDone = ::finishCapture,
            onNext = { hint = null; done = null; lifecycleScope.launch { note.next() } },
            onPen = if (canDraw && note.value.text.isBlank()) ({ mode(true) }) else null,
            onExpand = note.id?.let { id -> { expand(id) } },
            onRemind = { h ->
                hint = null; done = line to res.getString(R.string.note_reminded, h.title)
                lifecycleScope.launch { withContext(NonCancellable) { container.today.addTodo(h.title, h.date, h.time, if (h.time != null) 0 else null) } }
            },
        )
        NoteCard(note, ops, hint, done?.takeIf { it.first == line }?.second)
    }

    private fun mode(drawn: Boolean) { pen = drawn; prefs.edit().putBoolean(KEY_PEN, drawn).apply() }

    /** The same file as a text document: more room, headings, export. */
    private fun expand(id: String) {
        lifecycleScope.launch {
            withContext(NonCancellable) { note.saveNow(); container.library.setKind(id, DocKind.TEXT) }
            startActivity(vn.noteri.widget.WidgetIntents.doc(this@QuickCaptureActivity, id, 0)); finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_ID, note.id); outState.putBoolean(KEY_PEN, pen)
    }

    private suspend fun saveAll() = withContext(NonCancellable) { ink.saveNow(); note.saveNow() }

    override fun onStop() {
        super.onStop()
        prefs.edit().putInt(KEY_COLOR, note.color).apply()
        // Never lose a word: written in the app's scope, which outlives this screen.
        container.appScope.launch { saveAll() }
    }

    private fun finishCapture() { lifecycleScope.launch { saveAll(); finish() } }

    @Suppress("DEPRECATION")
    override fun finish() { super.finish(); overridePendingTransition(0, 0) }

    private companion object { const val KEY_ID = "id"; const val KEY_PEN = "pen"; const val KEY_COLOR = "color"; const val HINT_WAIT_MS = 250L }
}
