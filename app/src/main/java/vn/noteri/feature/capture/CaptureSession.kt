package vn.noteri.feature.capture

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.mutableIntStateOf
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument

/**
 * One quick-capture sitting: a one-page [document], simple undo/redo, and autosave (debounced 1 s after each stroke,
 * plus [saveNow] on pause/close) so ink is never lost. The first save creates the notebook; later saves update it.
 */
class CaptureSession(
    private val save: suspend (existing: String?, ink: PageInk) -> String,
    private val scope: CoroutineScope,
    private val onChanged: () -> Unit = {},
) : SurfaceCallbacks {
    val document = InkDocument(listOf(PageInk()))
    private var docId: String? = null
    private var job: Job? = null
    private val undone = ArrayList<InkStroke>()
    private val done = ArrayList<InkStroke>()

    /** Bumped on every change so the undo/redo buttons (read in composition) follow the plain lists below. */
    private val version = mutableIntStateOf(0)
    private val saveLock = Mutex()
    val canUndo get() = version.intValue >= 0 && done.isNotEmpty()
    val canRedo get() = version.intValue >= 0 && undone.isNotEmpty()
    val isEmpty get() = document.strokeCount() == 0

    override fun commit(page: Int, stroke: InkStroke) {
        document.add(0, listOf(stroke)); done += stroke; undone.clear(); changed()
    }

    override fun undo() {
        val s = done.removeLastOrNull() ?: return
        document.remove(0, setOf(s.id)); undone += s; changed()
    }

    override fun redo() {
        val s = undone.removeLastOrNull() ?: return
        document.add(0, listOf(s)); done += s; changed()
    }

    override fun eraseLive(page: Int, ids: Set<Long>) { document.remove(0, ids); changed() }
    override fun eraseEnd() {}
    override fun visiblePage(page: Int) {}
    override fun stylusSeen() {}
    override fun drawing(active: Boolean) {}

    private fun changed() { version.intValue++; onChanged(); job?.cancel(); job = scope.launch { delay(1000); saveNow() } }

    /** Saves when there is something to keep (an emptied sitting only rewrites an already created notebook). */
    suspend fun saveNow() {
        job?.cancel()
        // One save at a time: "Xong" and onStop both call this, and two concurrent first saves made two notebooks.
        saveLock.withLock {
            if (isEmpty && docId == null) return
            docId = save(docId, document.snapshot(0))
        }
    }
}
