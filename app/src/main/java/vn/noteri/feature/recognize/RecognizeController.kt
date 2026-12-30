package vn.noteri.feature.recognize

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.feature.settings.AppSettings
import java.util.concurrent.TimeUnit

enum class RecognizeState { IDLE, DOWNLOADING, FAILED }

/** A handwritten match: which page, and the words around the hit. */
data class TextHit(val docId: String, val pageIndex: Int, val snippet: String)

/**
 * Switch for handwriting recognition: consent → model download → background indexing; off → index erased.
 * Searching reads only the local FTS table, so it works offline and with the setting off (it then finds nothing).
 */
class RecognizeController(
    private val context: Context,
    private val settings: AppSettings,
    private val db: AppDatabase,
    val indexer: RecognitionIndexer,
    private val recognizer: Recognizer,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(RecognizeState.IDLE)
    val state: StateFlow<RecognizeState> = _state

    /** The user agreed on the consent sheet (or flipped the switch on). */
    fun enable() {
        scope.launch {
            settings.setRecognize(1)
            _state.value = RecognizeState.DOWNLOADING
            val ok = recognizer.modelReady() || recognizer.downloadModel()
            _state.value = if (ok) RecognizeState.IDLE else RecognizeState.FAILED
            schedule(now = ok)
        }
    }

    fun retryDownload() = enable()

    /** Off: stop the work and forget every recognised text (the ink itself is untouched). */
    fun disable() {
        scope.launch {
            settings.setRecognize(2)
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
            WorkManager.getInstance(context).cancelUniqueWork(NOW)
            db.pageText().clear()
            _state.value = RecognizeState.IDLE
        }
    }

    /** On app start: keep the periodic job registered while the setting is on. */
    fun ensureScheduled() {
        scope.launch { if (settings.current().recognize == 1) schedule(now = false) }
    }

    private fun schedule(now: Boolean) {
        val wm = WorkManager.getInstance(context)
        val idleCharging = Constraints.Builder().setRequiresCharging(true).setRequiresDeviceIdle(true).build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RecognizeWorker>(12, TimeUnit.HOURS).setConstraints(idleCharging).build())
        if (now) wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<RecognizeWorker>().build())
    }

    private val pages = vn.noteri.core.data.files.PageStore(vn.noteri.core.data.files.DocFiles(context.filesDir))
    private fun typed(id: String) = pages.typed(id)

    suspend fun search(query: String, limit: Int = 40): List<TextHit> {
        val match = PageTextQuery.match(query) ?: return emptyList()
        return runCatching { db.pageText().search(match, limit * 3).filterNot { typed(it.doc) }.take(limit) }.getOrDefault(emptyList())
            .map { TextHit(it.doc, it.pageIndex, PageTextQuery.snippet(it.text, query)) }
            .sortedWith(compareBy({ it.docId }, { it.pageIndex }))
    }

    companion object {
        const val PERIODIC = "recognize-periodic"
        const val NOW = "recognize-now"
    }
}
