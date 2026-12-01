package vn.noteri.feature.backup

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import vn.noteri.core.data.db.PageEntity
import java.io.File
import java.io.IOException
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** What the "Khôi phục" dialog shows before anything is touched. */
data class BackupPreview(
    val legacy: Boolean, val allScope: Boolean, val createdAt: Long, val docs: Int, val folders: Int, val sizeBytes: Long,
    val rootName: String? = null,
)

/** Reads and validates v2 backups. Never touches live data: [stage] only writes below [workDir]. */
class BackupReader(private val workDir: File) {
    fun open(file: File): ZipFile = try {
        ZipFile(file)
    } catch (e: ZipException) {
        throw BackupException(if (file.length() < MIN_ZIP) BackupError.NotBackup else BackupError.Truncated, e)
    } catch (e: IOException) {
        throw BackupException(BackupError.Truncated, e)
    }

    fun manifest(zip: ZipFile): BackupManifest {
        val e = zip.getEntry("manifest.json") ?: throw BackupException(BackupError.NotBackup)
        val m = try {
            BackupJson.decodeFromString<BackupManifest>(zip.getInputStream(e).use { String(it.readBytes()) })
        } catch (x: SerializationException) { throw BackupException(BackupError.Invalid, x) }
        catch (x: IllegalArgumentException) { throw BackupException(BackupError.Invalid, x) }
        catch (x: IOException) { throw BackupException(BackupError.Truncated, x) }
        if (m.app != BACKUP_APP) throw BackupException(BackupError.NotBackup)
        if (m.fmt > BACKUP_FORMAT) throw BackupException(BackupError.TooNew)
        validate(m)
        return m
    }

    fun preview(file: File): BackupPreview = open(file).use { zip ->
        val m = manifest(zip)
        BackupPreview(false, m.scope == BackupManifest.SCOPE_ALL, m.createdAt, m.docs.size, m.folders.size, file.length(),
            m.folders.firstOrNull { it.id == m.rootFolderId }?.name)
    }

    /** Extracts every doc into `<workDir>/stage/<docId>` and returns the plan. Cleans up after itself on failure. */
    fun stage(file: File, progress: BackupProgress = BackupProgress.None): RestorePlan {
        val root = File(workDir, "stage").also { it.deleteRecursively(); it.mkdirs() }
        try {
            open(file).use { zip ->
                val m = manifest(zip)
                val ids = m.docs.map { it.id }.toSet()
                val staged = HashMap<String, File>()
                for (d in m.docs) staged[d.id] = File(root, d.id).also { it.mkdirs() }
                var n = 0
                val entries = zip.entries().toList().filter { it.name.startsWith("docs/") && !it.isDirectory }
                for (e in entries) {
                    progress.check()
                    val rel = e.name.removePrefix("docs/")
                    val id = rel.substringBefore('/')
                    if (id !in ids || rel.indexOf('/') < 0) continue
                    val sub = rel.substringAfter('/')
                    val out = File(staged.getValue(id), sub)
                    if (!out.canonicalPath.startsWith(staged.getValue(id).canonicalPath + File.separator)) throw BackupException(BackupError.Invalid)
                    out.parentFile?.mkdirs()
                    try { zip.getInputStream(e).use { i -> out.outputStream().use { i.copyTo(it, BUF) } } }
                    catch (x: java.util.zip.ZipException) { throw BackupException(BackupError.Truncated, x) }
                    progress.update(++n / entries.size.coerceAtLeast(1).toFloat(), "")
                }
                for (d in m.docs) if (d.kind == "PDF" && !File(staged.getValue(d.id), "source.pdf").exists()) throw BackupException(BackupError.Incomplete)
                return RestorePlan(
                    m.folders.map { it.entity() }, m.docs.map { it.entity() }, m.pages.map(::pageOf), staged,
                    today = if (m.scope == BackupManifest.SCOPE_ALL) m.today else null,
                    settings = m.settings,
                    counts = mapOf("docs" to m.docs.size, "folders" to m.folders.size),
                )
            }
        } catch (e: Throwable) {
            root.deleteRecursively()
            throw if (e is BackupException || e is BackupCancelled) e else BackupException(BackupError.Failed, e)
        }
    }

    private fun pageOf(p: PageDto): PageEntity = p.entity()

    private fun validate(m: BackupManifest) {
        val folderIds = m.folders.map { it.id }
        val docIds = m.docs.map { it.id }
        if (folderIds.toSet().size != folderIds.size || docIds.toSet().size != docIds.size) throw BackupException(BackupError.Invalid)
        if (docIds.any { !safeId(it) } || folderIds.any { !safeId(it) }) throw BackupException(BackupError.Invalid)
        if (m.docs.any { it.folderId != null && it.folderId !in folderIds && m.scope == BackupManifest.SCOPE_ALL }) throw BackupException(BackupError.Invalid)
        if (m.pages.any { it.docId !in docIds }) throw BackupException(BackupError.Invalid)
    }

    private fun safeId(id: String) = id.isNotEmpty() && id.length <= MAX_ID && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    private companion object {
        const val MIN_ZIP = 22L
        const val BUF = 64 * 1024
        const val MAX_ID = 80
    }
}
