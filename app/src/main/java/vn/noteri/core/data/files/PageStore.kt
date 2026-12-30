package vn.noteri.core.data.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.noteri.core.model.PageInk
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads and writes page ink (`docs/<id>/pages/<n>.ink`). One [Mutex] per doc so autosave, thumbnails and export
 * never race. Never replaces a non-empty page with an empty one unless the caller says the user erased it.
 */
class PageStore(private val files: DocFiles) {
    private val locks = ConcurrentHashMap<String, Mutex>()
    fun lock(docId: String): Mutex = locks.getOrPut(docId) { Mutex() }

    fun inkFile(docId: String, page: Int) = File(files.dir(docId), "pages/$page.ink")

    suspend fun read(docId: String, page: Int): PageInk = withContext(Dispatchers.IO) {
        lock(docId).withLock { readUnlocked(docId, page) }
    }

    /** Typed documents (texts and quick notes) keep their words in `text.md`, not in ink. */
    fun typed(docId: String) = File(files.dir(docId), vn.noteri.feature.text.TextStore.NAME).exists()
    fun objectsFile(docId: String, page: Int) = File(files.dir(docId), "pages/$page.json")

    /** Raw `pages/<n>.json` per page (null = none); decoded by the editor's ObjectCodec. */
    suspend fun readObjectBytes(docId: String, pageCount: Int): List<ByteArray?> = withContext(Dispatchers.IO) {
        lock(docId).withLock { List(pageCount) { n -> objectsFile(docId, n).takeIf { it.exists() }?.readBytes() } }
    }

    /** Keeps the unreadable original beside it (`.bak`) before the next save replaces it. */
    suspend fun keepObjectBackup(docId: String, page: Int) = withContext(Dispatchers.IO) {
        lock(docId).withLock {
            val f = objectsFile(docId, page)
            if (f.exists()) f.copyTo(File(f.path + ".bak"), overwrite = true)
        }
    }

    suspend fun readAll(docId: String, pageCount: Int): List<PageInk> = withContext(Dispatchers.IO) {
        lock(docId).withLock { List(pageCount) { readUnlocked(docId, it) } }
    }

    /** [erased] = the page became empty through explicit erase/delete commands. */
    suspend fun write(docId: String, page: Int, ink: PageInk, erased: Boolean) = withContext(Dispatchers.IO) {
        lock(docId).withLock { writeUnlocked(docId, page, ink, erased) }
    }

    /** Saves every page in [pages] (index → ink) and removes files past [pageCount] in one locked pass. */
    suspend fun writePages(
        docId: String, pages: Map<Int, PageInk>, erased: Set<Int>, pageCount: Int,
        objects: Map<Int, ByteArray?> = emptyMap(),
    ) = withContext(Dispatchers.IO) {
        lock(docId).withLock {
            for ((n, ink) in pages) writeUnlocked(docId, n, ink, n in erased)
            // Objects: null = the page has none (delete the file).
            for ((n, bytes) in objects) {
                val f = objectsFile(docId, n)
                if (bytes == null) { if (f.exists()) f.delete() } else files.writeAtomic(f, bytes)
            }
            File(files.dir(docId), "pages").listFiles()?.forEach { f ->
                val n = f.name.substringBefore('.').toIntOrNull()
                if ((f.name.endsWith(".ink") || f.name.endsWith(".json")) && n != null && n >= pageCount) f.delete()
            }
        }
    }

    private fun readUnlocked(docId: String, page: Int): PageInk {
        val f = inkFile(docId, page)
        if (!f.exists()) return PageInk()
        return runCatching { StrokeCodec.decode(f.readBytes()) }.getOrElse { PageInk() }
    }

    private fun writeUnlocked(docId: String, page: Int, ink: PageInk, erased: Boolean) {
        val f = inkFile(docId, page)
        if (ink.isEmpty) {
            if (erased || !f.exists()) { if (f.exists()) f.delete() }
            return
        }
        files.writeAtomic(f, StrokeCodec.encode(ink))
    }
}
