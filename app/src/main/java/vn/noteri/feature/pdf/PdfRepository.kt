package vn.noteri.feature.pdf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.PageEntity
import vn.noteri.core.data.db.toEntity
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.PageLayout
import java.io.File
import java.io.IOException
import java.util.UUID

/** PDF documents: import into `docs/<id>/source.pdf`, page geometry in Room, per-doc caches. */
class PdfRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val files: DocFiles,
    private val opener: PdfOpener = PdfEngines.forContext(context),
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    fun sourceFile(docId: String) = File(files.dir(docId), SOURCE)
    fun cacheDir(docId: String) = File(context.cacheDir, "pdf/$docId")

    /**
     * Copies the PDF behind [uri] into the app, checks it opens, stores its page sizes and creates the document.
     * [onProgress] gets 0..1 while copying, or -1 when the size is unknown. Cancelling the calling coroutine removes
     * the partial copy. Throws [PdfOpenException] for broken or password-protected files.
     */
    suspend fun import(uri: Uri, folderId: String?, onProgress: (Float) -> Unit = {}): Doc = withContext(Dispatchers.IO) {
        val id = newId()
        try {
            val name = displayName(uri)
            copy(uri, id, onProgress)
            val sizes = opener.open(sourceFile(id)).use { it.pageSizes() }
            ensureActive()
            val now = clock()
            val doc = Doc(id, folderId, DocKind.PDF, name, Paper(), sizes.size, 0, db.docs().maxSort() + 1, now, now, now)
            val rows = sizes.mapIndexed { i, s -> PageEntity(id, i, s.widthPt, s.heightPt, "pdf:$i") }
            db.withTransaction { db.docs().upsert(doc.toEntity()); db.pages().upsertAll(rows) }
            files.writeMeta(doc)
            doc
        } catch (e: Throwable) {
            withContext(NonCancellable) { files.deleteDoc(id) }
            throw e
        }
    }

    private suspend fun copy(uri: Uri, id: String, onProgress: (Float) -> Unit) {
        val dir = files.dir(id).also { it.mkdirs() }
        val tmp = File(dir, "$SOURCE.tmp")
        val total = size(uri)
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("cannot open $uri")
        input.use { src ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(COPY_BUFFER)
                var done = 0L
                while (true) {
                    val n = src.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    onProgress(if (total > 0) (done.toFloat() / total).coerceAtMost(1f) else -1f)
                    // Throws when the user cancels: a big import must stop within one buffer, not at the end.
                    currentCoroutineContext().ensureActive()
                }
                out.flush(); out.fd.sync()
            }
        }
        check(tmp.renameTo(sourceFile(id))) { "rename failed" }
    }

    private fun size(uri: Uri): Long = query(uri, OpenableColumns.SIZE)?.toLongOrNull()
        ?: runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull()?.takeIf { it > 0 }
        ?: -1L

    private fun displayName(uri: Uri): String {
        val raw = query(uri, OpenableColumns.DISPLAY_NAME) ?: uri.lastPathSegment ?: ""
        return raw.removeSuffix(".pdf").removeSuffix(".PDF").trim()
    }

    private fun query(uri: Uri, column: String): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    }.getOrNull()

    /** Page geometry of a PDF document, in page order. */
    suspend fun loadPages(docId: String): List<PageGeom> = withContext(Dispatchers.IO) {
        db.pages().forDoc(docId).map { PageGeom.fromBackground(it.widthPt, it.heightPt, it.background, it.index) }
    }

    /** Rewrites the page rows after pages were inserted or deleted. */
    suspend fun savePages(docId: String, pages: List<PageGeom>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.pages().deleteForDoc(docId)
            db.pages().upsertAll(pages.mapIndexed { i, g -> PageEntity(docId, i, g.widthPt, g.heightPt, g.background()) })
        }
    }

    /** Opens the stored PDF; null when the file is missing or no longer opens. */
    suspend fun open(docId: String): PdfSource? = withContext(Dispatchers.IO) {
        val f = sourceFile(docId)
        if (!f.exists()) null else runCatching { opener.open(f) }.getOrNull()
    }

    /** Page 0 of the stored PDF as the library cover, [widthPx] wide. Null if it cannot be rendered. */
    suspend fun renderCover(docId: String, widthPx: Int): android.graphics.Bitmap? {
        val src = open(docId) ?: return null
        return try {
            val size = src.pageSizes().firstOrNull() ?: return null
            val h = (widthPx * size.heightPt / size.widthPt).toInt().coerceAtLeast(1)
            val bmp = android.graphics.Bitmap.createBitmap(widthPx, h, android.graphics.Bitmap.Config.ARGB_8888)
            src.render(0, bmp, widthPx / size.widthPt, 0, 0)
            bmp
        } catch (e: Exception) { null } finally { src.close() }
    }

    companion object {
        const val SOURCE = "source.pdf"
        private const val COPY_BUFFER = 64 * 1024
        val WORLD_WIDTH = PageLayout.PAGE_W
    }
}
