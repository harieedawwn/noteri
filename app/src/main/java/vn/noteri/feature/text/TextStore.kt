package vn.noteri.feature.text

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.PageText
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.recognize.PageTextQuery
import vn.noteri.feature.recognize.TextHit
import java.io.File
import java.io.IOException
import java.io.InputStream

/** A shared text (no file) or a file to open, waiting for the library. */
sealed interface IncomingText {
    class OfFile(val uri: Uri) : IncomingText
    class OfText(val text: String, val title: String) : IncomingText
}

class NotTextException : IOException()
class TooLongException : IOException()

/** `docs/<id>/text.md`: reading, atomic writing, import and the search index of text documents. */
class TextStore(private val db: AppDatabase, private val files: DocFiles, private val library: LibraryRepository) {
    private val indexing = Mutex()

    fun file(docId: String) = File(files.dir(docId), NAME)

    /** Empty for a new document; throws when the file exists but cannot be read (the caller must then not save over it). */
    suspend fun read(docId: String): String = withContext(Dispatchers.IO) {
        val f = file(docId)
        if (f.exists()) String(f.readBytes(), Charsets.UTF_8) else ""
    }

    suspend fun write(docId: String, text: String) = withContext(Dispatchers.IO) { files.writeAtomic(file(docId), text.toByteArray()) }

    suspend fun create(title: String, text: String, folderId: String?): Doc {
        val doc = library.createDoc(DocKind.TEXT, title, Paper(), folderId)
        // No empty shell in the library when the disk is full.
        if (text.isNotEmpty()) try { write(doc.id, text) } catch (e: Exception) { runCatching { library.trashDoc(doc.id) }; throw e }
        return doc
    }

    /** Copies [uri] into a new document; the original is only read. */
    suspend fun import(resolver: ContentResolver, uri: Uri, folderId: String?): Doc = withContext(Dispatchers.IO) {
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        val bytes = (resolver.openInputStream(uri) ?: throw IOException("cannot open")).use(::readLimited)
        create(title(name), TextDecode.decode(bytes) ?: throw NotTextException(), folderId)
    }

    private fun readLimited(s: InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(BUF)
        while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > MAX_BYTES) throw TooLongException() }
        return out.toByteArray()
    }

    /**
     * Brings the search table in step with the files: a restore, a copy or a switched-off handwriting search leave gaps.
     * Long texts take several rows (`pageIndex` = part) because one database row must stay under 2 MB.
     */
    suspend fun syncIndex() = withContext(Dispatchers.IO) {
        indexing.withLock {
            val live = db.docs().live()
            val docs = live.filter { it.kind == DocKind.TEXT.name || it.kind == DocKind.NOTE.name && file(it.id).exists() }
            val known = db.pageText().stamps().groupBy { it.docId }
            (known.keys - live.mapTo(HashSet()) { it.id }).forEach { db.pageText().deleteDoc(it) }
            for (d in docs) {
                val f = file(d.id)
                val stamp = if (f.exists()) f.lastModified() else 0L
                if (known[d.id]?.all { it.stamp == stamp } == true || stamp == 0L && d.id !in known) continue
                val parts = runCatching { parts(String(f.readBytes(), Charsets.UTF_8)) }.getOrDefault(emptyList())
                db.withTransaction {
                    db.pageText().deleteDoc(d.id)
                    parts.forEachIndexed { i, p -> db.pageText().insert(PageText(doc = d.id, pageIndex = i, stamp = stamp, text = p, body = PageTextQuery.body(p))) }
                }
            }
        }
    }

    suspend fun search(query: String, limit: Int = 40): List<TextHit> {
        val match = PageTextQuery.match(query) ?: return emptyList()
        runCatching { syncIndex() }
        return runCatching { db.pageText().search(match, limit * 3).filter { file(it.doc).exists() }.take(limit) }.getOrDefault(emptyList())
            .distinctBy { it.doc }.map { TextHit(it.doc, it.pageIndex, PageTextQuery.snippet(it.text, query)) }
    }

    /** First lines for the library cover. */
    suspend fun head(docId: String): String = withContext(Dispatchers.IO) {
        val f = file(docId)
        if (!f.exists()) "" else runCatching { f.inputStream().use { s -> val b = ByteArray(HEAD); val n = s.read(b); if (n <= 0) "" else String(b, 0, n, Charsets.UTF_8).trimEnd('\uFFFD') } }.getOrDefault("")
    }

    companion object {
        const val NAME = "text.md"
        const val MAX_BYTES = 2 * 1024 * 1024
        private const val BUF = 64 * 1024
        private const val HEAD = 1200
        private const val PART = 60_000

        /** Display text (markers gone, so a search for a word also finds it when half of it is bold), cut at line ends. */
        fun parts(text: String): List<String> {
            val out = ArrayList<String>(); val sb = StringBuilder()
            for ((s, l) in Markdown.parse(text)) {
                val p = if (l.kind == MdKind.FENCE) continue else Markdown.plain(s, l)
                for (piece in p.chunked(PART)) {
                    if (sb.length + piece.length > PART) { out += sb.toString(); sb.clear() }
                    sb.append(piece).append('\n')
                }
            }
            if (sb.isNotBlank()) out += sb.toString()
            return out
        }

        private fun title(name: String): String {
            val ext = name.substringAfterLast('.', "").lowercase()
            return if (ext in setOf("md", "markdown", "txt", "text")) name.substringBeforeLast('.') else name
        }

        /** Name for an untitled text: its first line without marks. */
        fun titleOf(text: String): String? = Markdown.parse(text.take(HEAD)).firstNotNullOfOrNull { (s, l) ->
            if (l.kind == MdKind.FENCE) null else Markdown.plain(s, l).trim().takeIf { it.isNotEmpty() }
        }?.let { PageTextQuery.title(it) }
    }
}
