package vn.noteri

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.feature.backup.BackupService
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

/** One isolated "device": its own database file, files dir and cache, plus a [BackupService] over them. */
class BackupHarness(val name: String, afterFileSwap: () -> Unit = {}) {
    val ctx: Context = ApplicationProvider.getApplicationContext()
    val root = File(ctx.cacheDir, "bk-$name").apply { deleteRecursively(); mkdirs() }
    val cache = File(ctx.cacheDir, "bk-$name-cache").apply { deleteRecursively(); mkdirs() }
    val db: AppDatabase = Room.databaseBuilder(ctx, AppDatabase::class.java, "bk-$name.db").allowMainThreadQueries().build()
    val files = DocFiles(root)
    var n = 0
    val repo = LibraryRepository(db, files, clock = { 5_000L + n }, newId = { "id${++n}" })
    val service = BackupService(db, files, root, cache, "1.0", settings = { mapOf("theme" to "Dark") }, clock = { 7_000L },
        afterFileSwap = afterFileSwap)

    fun close() { db.close(); root.deleteRecursively(); cache.deleteRecursively(); ctx.deleteDatabase("bk-$name.db") }

    fun exportBytes(folderId: String? = null): ByteArray = kotlinx.coroutines.runBlocking {
        ByteArrayOutputStream().also { service.export(it, folderId) }.toByteArray()
    }

    /** Sorted `relative path -> size` of everything under docs/, to compare disk state. */
    fun tree(): Map<String, Long> = File(root, "docs").walkTopDown().filter { it.isFile }
        .associate { it.relativeTo(root).invariantSeparatorsPath to it.length() }
}

/** Builds an old-web-app `.noteri` v1 file entry by entry (docs/spec/data.md). */
class LegacyFileBuilder {
    private val out = ByteArrayOutputStream()
    var count = 0
    init { out.write(byteArrayOf(78, 79, 84, 69, 82, 73, 1, 0)) }

    fun str(key: String, text: String) = entry(0, key, "", text.toByteArray())
    fun blob(key: String, mime: String, data: ByteArray) = entry(1, key, mime, data)

    private fun entry(kind: Int, key: String, mime: String, data: ByteArray) {
        val k = key.toByteArray(); val m = mime.toByteArray()
        DataOutputStream(out).apply {
            writeByte(kind); writeShort(k.size); writeShort(m.size)
            writeInt((data.size.toLong() ushr 32).toInt()); writeInt(data.size)
            write(k); write(m); write(data)
        }
        count++
    }

    fun finish(withEnd: Boolean = true): ByteArray {
        if (withEnd) str("end", """{"n":$count}""")
        return out.toByteArray()
    }
}
