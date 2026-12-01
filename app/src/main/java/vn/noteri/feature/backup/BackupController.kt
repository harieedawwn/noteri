package vn.noteri.feature.backup

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import vn.noteri.R

/** UI state of the backup flow: one dialog at a time. */
sealed interface BackupUi {
    data object Idle : BackupUi
    data class Working(@StringRes val label: Int, val progress: Float) : BackupUi
    /** A file was read; the user picks "Thêm vào hiện có" or "Thay thế tất cả". */
    data class Choose(val file: PreparedBackup) : BackupUi
    data class Done(val text: String) : BackupUi
    data class Error(@StringRes val message: Int) : BackupUi
}

/** Drives [BackupService] from the settings screen: SAF streams in/out, progress, cancel, result text. */
class BackupController(
    private val context: Context,
    private val service: BackupService,
    private val scope: CoroutineScope,
) {
    private val _ui = MutableStateFlow<BackupUi>(BackupUi.Idle)
    val ui: StateFlow<BackupUi> = _ui
    private var job: Job? = null
    @Volatile private var cancelled = false

    private val progress = object : BackupProgress {
        override fun update(fraction: Float, label: String) {
            val w = _ui.value
            if (w is BackupUi.Working) _ui.value = w.copy(progress = fraction)
        }
        override fun check() { if (cancelled) throw BackupCancelled() }
    }

    fun exportAll(uri: Uri) = run(R.string.backup_working_export) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw BackupException(BackupError.Failed)
        out.use { service.export(it, null, progress) }
        BackupUi.Done(context.getString(R.string.backup_ok))
    }

    fun exportFolder(uri: Uri, folderId: String) = run(R.string.backup_working_export) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw BackupException(BackupError.Failed)
        out.use { service.export(it, folderId, progress) }
        BackupUi.Done(context.getString(R.string.backup_ok))
    }

    /** Reads a picked file (v2 or v1) and shows the choose dialog. */
    fun open(uri: Uri) = run(R.string.backup_working_read) {
        val input = context.contentResolver.openInputStream(uri) ?: throw BackupException(BackupError.Failed)
        BackupUi.Choose(input.use { service.prepare(it, progress) })
    }

    fun restore(p: PreparedBackup, mode: RestoreMode, targetFolderId: String? = null) =
        run(if (mode == RestoreMode.Replace) R.string.backup_working_replace else R.string.backup_working_restore) {
            val s = try { service.restore(p, mode, targetFolderId, progress) } finally { service.discard(p) }
            BackupUi.Done(summaryText(p.preview.legacy, s))
        }

    fun cancel() { cancelled = true }

    fun dismiss() {
        (_ui.value as? BackupUi.Choose)?.let { service.discard(it.file) }
        if (_ui.value !is BackupUi.Working) _ui.value = BackupUi.Idle
    }

    private fun run(@StringRes label: Int, block: suspend () -> BackupUi) {
        if (job?.isActive == true) return
        cancelled = false
        _ui.value = BackupUi.Working(label, 0f)
        job = scope.launch {
            _ui.value = try { block() }
            catch (e: BackupCancelled) { BackupUi.Idle }
            catch (e: BackupException) { BackupUi.Error(e.error.res) }
            catch (e: Exception) { BackupUi.Error(BackupError.Failed.res) }
        }
    }

    private fun summaryText(legacy: Boolean, s: RestoreSummary): String {
        if (!legacy) return context.getString(R.string.backup_done_restore, s.docs)
        val parts = listOf(
            "notebooks" to R.string.backup_count_notebooks, "pdfs" to R.string.backup_count_pdfs,
            "images" to R.string.backup_count_images, "audios" to R.string.backup_count_audios,
        ).mapNotNull { (k, r) -> s.counts[k]?.takeIf { it > 0 }?.let { context.getString(r, it) } }
        val head = context.getString(R.string.backup_done_import, parts.joinToString(", ").ifEmpty { "0" })
        return if (s.unreadable > 0) head + " " + context.getString(R.string.backup_unreadable, s.unreadable) else head
    }
}
