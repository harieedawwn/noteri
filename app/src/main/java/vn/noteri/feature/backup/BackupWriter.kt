package vn.noteri.feature.backup

import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.library.descendantIds
import vn.noteri.core.data.db.toModel
import java.io.File
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Streams a v2 backup (`docs/spec/data.md`). Output is deterministic for the same data and [clock]: entries are sorted and
 * carry the manifest time, so a restore followed by a new backup is byte-equal. Media is stored, json/ink deflated.
 */
class BackupWriter(
    private val db: AppDatabase,
    private val files: DocFiles,
    private val appVersion: String,
    private val settings: () -> Map<String, String> = { emptyMap() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Builds the manifest for everything (folderId = null) or for [folderId] and its subfolders. */
    suspend fun manifest(folderId: String? = null): BackupManifest {
        val allFolders = db.folders().live()
        val ids = if (folderId == null) null else descendantIds(allFolders.map { it.toModel() }, folderId).toSet()
        val folders = allFolders.filter { ids == null || it.id in ids }.sortedBy { it.id }
            .map { f -> f.dto().let { if (f.id == folderId) it.copy(parentId = null) else it } }
        val docs = db.docs().observeAll().first().filter { ids == null || it.folderId in ids }.sortedBy { it.id }
        val pages = docs.flatMap { d -> db.pages().forDoc(d.id) }.map { it.dto() }
        val today = if (folderId != null) TodayData() else TodayData(
            todos = db.todos().all().sortedBy { it.id }.map { it.dto() },
            cards = db.todayCards().observeAll().first().sortedBy { it.id }.map { it.dto() },
            dayMarks = db.dayMarks().observeRange("0000-01-01", "9999-12-31").first().sortedBy { it.date }.map { it.dto() },
            timetable = db.timetable().all().map { it.dto() },
        )
        return BackupManifest(
            appVersion = appVersion, createdAt = clock(),
            scope = if (folderId == null) BackupManifest.SCOPE_ALL else BackupManifest.SCOPE_FOLDER,
            rootFolderId = folderId, folders = folders, docs = docs.map { it.dto() }, pages = pages,
            today = today, settings = if (folderId == null) settings() else emptyMap(),
        )
    }

    suspend fun write(out: OutputStream, folderId: String? = null, progress: BackupProgress = BackupProgress.None) {
        val m = manifest(folderId)
        ZipOutputStream(out.buffered()).use { zip ->
            zip.setLevel(DEFLATE_LEVEL)
            putBytes(zip, "manifest.json", BackupJson.encodeToString(m).toByteArray(), m.createdAt)
            m.docs.forEachIndexed { i, d ->
                progress.check()
                progress.update(i / m.docs.size.coerceAtLeast(1).toFloat(), d.title)
                val dir = files.dir(d.id)
                dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }
                    .sortedBy { it.relativeTo(dir).invariantSeparatorsPath }.forEach { f ->
                        progress.check()
                        putFile(zip, "docs/${d.id}/${f.relativeTo(dir).invariantSeparatorsPath}", f, m.createdAt)
                    }
            }
        }
        progress.update(1f, "")
    }

    private fun putBytes(zip: ZipOutputStream, name: String, data: ByteArray, time: Long) {
        zip.putNextEntry(ZipEntry(name).apply { this.time = time })
        zip.write(data); zip.closeEntry()
    }

    private fun putFile(zip: ZipOutputStream, name: String, f: File, time: Long) {
        val e = ZipEntry(name).apply { this.time = time }
        if (isMedia(f.name)) {
            val crc = CRC32()
            f.inputStream().use { s -> val b = ByteArray(BUF); while (true) { val n = s.read(b); if (n < 0) break; crc.update(b, 0, n) } }
            e.method = ZipEntry.STORED; e.size = f.length(); e.compressedSize = f.length(); e.crc = crc.value
        }
        zip.putNextEntry(e)
        f.inputStream().use { it.copyTo(zip, BUF) }
        zip.closeEntry()
    }

    private fun isMedia(name: String) = name.substringAfterLast('.', "").lowercase() in MEDIA_EXT

    private companion object {
        const val BUF = 64 * 1024
        const val DEFLATE_LEVEL = 6
        val MEDIA_EXT = setOf("pdf", "png", "webp", "jpg", "jpeg", "m4a", "mp3", "ogg", "webm", "wav", "mp4", "bin")
    }
}
