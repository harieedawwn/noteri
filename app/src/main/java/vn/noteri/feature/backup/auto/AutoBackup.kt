package vn.noteri.feature.backup.auto

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.feature.backup.BackupService
import vn.noteri.feature.settings.AppSettings
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Weekly full backup (.noteri v2) into a folder the user picked once (Storage Access Framework, permission kept).
 * Keeps the newest [KEEP] files and never touches anything else in that folder.
 */
class AutoBackup(
    private val context: Context,
    private val settings: AppSettings,
    private val service: BackupService,
) {
    /** The user picked [tree] in the system folder picker. */
    suspend fun setFolder(tree: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        settings.setAutoBackupFolder(tree.toString())
        settings.setAutoBackupResult(0, "")
        schedule(now = true)
    }

    suspend fun stop() {
        settings.current().autoBackupUri.takeIf { it.isNotEmpty() }?.let { u ->
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(u), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        }
        settings.setAutoBackupFolder("")
        settings.setAutoBackupResult(0, "")
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        WorkManager.getInstance(context).cancelUniqueWork(NOW)
    }

    suspend fun ensureScheduled() { if (settings.current().autoBackupUri.isNotEmpty()) schedule(now = false) }

    private fun schedule(now: Boolean) {
        val wm = WorkManager.getInstance(context)
        val c = Constraints.Builder().setRequiresBatteryNotLow(true).build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).setConstraints(c).build())
        if (now) wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<AutoBackupWorker>().setConstraints(c).build())
    }

    /** Writes one backup now. True = saved; the outcome is also stored for the Sao lưu tile. */
    suspend fun runNow(today: LocalDate = LocalDate.now(), clock: () -> Long = System::currentTimeMillis): Boolean = withContext(Dispatchers.IO) {
        val tree = settings.current().autoBackupUri.takeIf { it.isNotEmpty() }?.let(Uri::parse) ?: return@withContext false
        val ok = runCatching { write(tree, today) }.isSuccess
        settings.setAutoBackupResult(clock(), if (ok) "ok" else "fail")
        ok
    }

    private suspend fun write(tree: Uri, today: LocalDate) {
        val r = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val doc = DocumentsContract.createDocument(r, parent, "application/octet-stream", fileName(today)) ?: error("cannot create")
        try {
            val out = r.openOutputStream(doc, "wt") ?: error("cannot open")
            out.use { service.export(it, null) }
        } catch (e: Throwable) {
            runCatching { DocumentsContract.deleteDocument(r, doc) }
            throw e
        }
        prune(tree, parent)
    }

    private fun prune(tree: Uri, parent: Uri) {
        val r = context.contentResolver
        val kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent))
        val found = ArrayList<Triple<String, String, Long>>() // doc id, name, modified
        r.query(kids, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
            while (c.moveToNext()) found += Triple(c.getString(0), c.getString(1).orEmpty(), c.getLong(2))
        }
        val doomed = toDelete(found.map { it.second to it.third })
        found.filter { f -> f.second to f.third in doomed }.forEach { f ->
            runCatching { DocumentsContract.deleteDocument(r, DocumentsContract.buildDocumentUriUsingTree(tree, f.first)) }
        }
    }

    companion object {
        const val KEEP = 4
        const val PERIODIC = "auto-backup-periodic"
        const val NOW = "auto-backup-now"
        private const val PREFIX = "Noteri-"
        private const val SUFFIX = ".noteri"

        fun fileName(day: LocalDate) = "$PREFIX$day$SUFFIX"

        /** Our own backup files in a folder listing. */
        fun isOurs(name: String) = name.startsWith(PREFIX) && (name.endsWith(SUFFIX) || Regex("\\(\\d+\\)\\.noteri$").containsMatchIn(name))

        /** Of (name, lastModified) pairs: the ones to delete so that only the newest [KEEP] backups remain. */
        fun toDelete(files: List<Pair<String, Long>>, keep: Int = KEEP): Set<Pair<String, Long>> =
            files.filter { isOurs(it.first) }.sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenByDescending { it.first }).drop(keep).toSet()

        /** "Backup" from `content://…/tree/primary%3ABackup`: the last path segment of the tree id, for the settings row. */
        fun folderName(uri: String): String {
            if (uri.isEmpty()) return ""
            val id = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(uri)) }.getOrNull() ?: return ""
            return id.substringAfter(':').substringAfterLast('/').ifEmpty { id }
        }
    }
}
