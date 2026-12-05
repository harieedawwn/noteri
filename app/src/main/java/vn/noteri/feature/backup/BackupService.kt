package vn.noteri.feature.backup

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.feature.backup.legacy.LegacyConverter
import vn.noteri.feature.backup.legacy.LegacyReader
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** A picked backup copied to the cache, with what the dialog needs to show. [file] is deleted by [BackupService.discard]. */
class PreparedBackup(val file: File, val preview: BackupPreview)

/**
 * Backup, restore and legacy import without any Android UI types, so it runs under Robolectric in tests.
 * [settings] and [applySettings] move the theme etc. in and out of the manifest.
 */
class BackupService(
    private val db: AppDatabase,
    private val files: DocFiles,
    private val filesRoot: File,
    private val cacheDir: File,
    private val appVersion: String,
    private val settings: suspend () -> Map<String, String> = { emptyMap() },
    private val applySettings: suspend (Map<String, String>) -> Unit = {},
    private val afterRestore: suspend () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
    private val afterFileSwap: () -> Unit = {},
) {
    private val work get() = File(filesRoot, "restore-tmp")

    suspend fun export(out: OutputStream, folderId: String? = null, progress: BackupProgress = BackupProgress.None) =
        withContext(Dispatchers.IO) {
            val snapshot = settings()
            BackupWriter(db, files, appVersion, { snapshot }, clock).write(out, folderId, progress)
        }

    /** Copies [input] to the cache and reads the preview. Errors are [BackupException]s; the copy is removed on failure. */
    suspend fun prepare(input: InputStream, progress: BackupProgress = BackupProgress.None): PreparedBackup = withContext(Dispatchers.IO) {
        val f = File(cacheDir, "pick-${clock()}.noteri").also { cacheDir.mkdirs() }
        try {
            f.outputStream().use { o ->
                val buf = ByteArray(BUF); var n = 0L
                while (true) {
                    progress.check()
                    val r = input.read(buf); if (r < 0) break
                    o.write(buf, 0, r); n += r
                }
            }
            PreparedBackup(f, preview(f, progress))
        } catch (e: Throwable) {
            f.delete()
            throw if (e is BackupException || e is BackupCancelled) e else BackupException(BackupError.Failed, e)
        }
    }

    private fun preview(f: File, progress: BackupProgress): BackupPreview {
        if (LegacyReader.isLegacy(f)) {
            val a = LegacyReader.read(f, File(work, "peek"), progress, skipBlobs = true)
            try {
                val m = a.manifest
                val all = m["scope"]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } != "folder"
                return BackupPreview(true, all, (m["t"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull() ?: 0L,
                    (m["docs"] as kotlinx.serialization.json.JsonArray).size, (m["folders"] as kotlinx.serialization.json.JsonArray).size, f.length())
            } finally { File(work, "peek").deleteRecursively() }
        }
        val head = f.inputStream().use { s -> ByteArray(2).also { s.read(it) } }
        if (head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) throw BackupException(BackupError.NotBackup)
        return BackupReader(work).preview(f)
    }

    fun discard(p: PreparedBackup) { p.file.delete() }

    /** "Thêm vào hiện có" ([RestoreMode.Add]) or "Thay thế tất cả" ([RestoreMode.Replace]). Either completes fully or changes nothing. */
    suspend fun restore(
        p: PreparedBackup, mode: RestoreMode, targetFolderId: String? = null, progress: BackupProgress = BackupProgress.None,
    ): RestoreSummary = withContext(Dispatchers.IO) {
        try {
            if (filesRoot.usableSpace < p.file.length() * SPACE_FACTOR) throw BackupException(BackupError.NoSpace)
            work.deleteRecursively(); work.mkdirs()
            val plan = if (p.preview.legacy) {
                val a = LegacyReader.read(p.file, File(work, "blobs"), progress)
                LegacyConverter(File(work, "stage"), pdfPageSizes = ::pdfSizes).convert(a, progress)
            } else BackupReader(work).stage(p.file, progress)
            progress.check()
            val summary = RestoreCommitter(db, filesRoot, cacheDir, afterFileSwap = afterFileSwap).commit(plan, mode, targetFolderId)
            if (mode == RestoreMode.Replace && plan.settings.isNotEmpty()) applySettings(plan.settings)
            afterRestore()
            summary
        } finally {
            work.deleteRecursively()
        }
    }

    private fun pdfSizes(f: File): List<Pair<Float, Float>> = runCatching {
        ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r -> List(r.pageCount) { i -> r.openPage(i).use { it.width.toFloat() to it.height.toFloat() } } }
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val BUF = 64 * 1024
        const val SPACE_FACTOR = 2.2
    }
}
