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
     * Copies the PDF behind [uri] into the app, checks it opens (page count + size of page 0 only) and creates the
     * document; the other pages' sizes are read lazily by [loadPages]. [onProgress] gets 0..1 while copying
     * (throttled: at most one call per percent), or -1 when the size is unknown. Cancelling the calling coroutine
     * removes the partial copy. Throws [PdfOpenException] for broken or password-protected files.
     */
    suspend fun import(uri: Uri, folderId: String?, onProgress: (Float) -> Unit = {}): Doc = withContext(Dispatchers.IO) {
        val id = newId()
        try {
            val name = displayName(uri)
            copy(uri, id, onProgress)
            val (count, first) = opener.open(sourceFile(id)).use { it.pageCount to it.pageSize(0) }
            ensureActive()
            val now = clock()
            val doc = Doc(id, folderId, DocKind.PDF, name, Paper(), count, 0, db.docs().maxSort() + 1, now, now, now)
            // Pages 1.. get a 0 x 0 placeholder until loadPages reads their real size.
            val rows = List(count) { i -> if (i == 0) PageEntity(id, 0, first.widthPt, first.heightPt, "pdf:0") else PageEntity(id, i, 0f, 0f, "pdf:$i") }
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
                var sent = -1f
                while (true) {
                    val n = src.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0) {
                        val f = (done.toFloat() / total).coerceAtMost(1f)
                        if (f - sent >= PROGRESS_STEP) { sent = f; onProgress(f) }
                    } else if (sent < 0f) { sent = 0f; onProgress(-1f) }
                    // Throws when the user cancels: a big import must stop within one buffer, not at the end.
                    currentCoroutineContext().ensureActive()
                }
                out.flush(); out.fd.sync()
            }
        }
        check(tmp.renameTo(sourceFile(id))) { "rename failed" }
        if (total > 0) onProgress(1f)
    }

    /** Unknown (-1) is fine: the sheet shows an indeterminate bar. No fallback that could download a cloud file first. */
    private fun size(uri: Uri): Long = query(uri, OpenableColumns.SIZE)?.toLongOrNull()?.takeIf { it > 0 }
        ?: if (uri.scheme == "file") uri.path?.let { File(it).length() }?.takeIf { it > 0 } ?: -1L else -1L

    private fun displayName(uri: Uri): String {
        val raw = query(uri, OpenableColumns.DISPLAY_NAME) ?: uri.lastPathSegment?.substringAfterLast('\\') ?: ""
        return raw.removeSuffix(".pdf").removeSuffix(".PDF").trim()
    }

    private fun query(uri: Uri, column: String): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    }.getOrNull()

    /**
     * Page geometry of a PDF document, in page order. Pages whose size was not read at import (0 x 0 rows) are read
     * now, once, and stored; a page that cannot be read takes the size of page 0.
     */
    suspend fun loadPages(docId: String): List<PageGeom> = withContext(Dispatchers.IO) {
        var rows = db.pages().forDoc(docId)
        val missing = rows.filter { it.widthPt <= 0f && it.background.startsWith("pdf:") }
        if (missing.isNotEmpty()) {
            val fixed = resolveSizes(docId, missing, rows.firstOrNull { it.widthPt > 0f })
            if (fixed.isNotEmpty()) {
                db.pages().upsertAll(fixed)
                val byIndex = fixed.associateBy { it.index }
                rows = rows.map { byIndex[it.index] ?: it }
            }
        }
        rows.map { PageGeom.fromBackground(it.widthPt, it.heightPt, it.background, it.index) }
    }

    private suspend fun resolveSizes(docId: String, missing: List<PageEntity>, fallback: PageEntity?): List<PageEntity> {
        val src = open(docId) ?: return emptyList()
        return try {
            missing.mapNotNull { row ->
                currentCoroutineContext().ensureActive()
                val n = row.background.removePrefix("pdf:").toIntOrNull() ?: row.index
                val s = runCatching { src.pageSize(n) }.getOrNull()
                    ?: fallback?.let { PdfPageSize(it.widthPt, it.heightPt) } ?: return@mapNotNull null
                row.copy(widthPt = s.widthPt, heightPt = s.heightPt)
            }
        } finally { src.close() }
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
        if (!f.exists()) null else try { opener.open(f) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { null }
    }

    /** Page 0 of the stored PDF as the library cover, [widthPx] wide. Null if it cannot be rendered. */
    suspend fun renderCover(docId: String, widthPx: Int): android.graphics.Bitmap? {
        val src = open(docId) ?: return null
        return try {
            val size = src.pageSize(0)
            val h = (widthPx * size.heightPt / size.widthPt).toInt().coerceAtLeast(1)
            val bmp = android.graphics.Bitmap.createBitmap(widthPx, h, android.graphics.Bitmap.Config.ARGB_8888)
            src.render(0, bmp, widthPx / size.widthPt, 0, 0)
            bmp
        } catch (e: kotlinx.coroutines.CancellationException) { throw e
        } catch (e: Throwable) { null } finally { src.close() }
    }

    companion object {
        const val SOURCE = "source.pdf"
        private const val COPY_BUFFER = 64 * 1024
        private const val PROGRESS_STEP = 0.01f
        val WORLD_WIDTH = PageLayout.PAGE_W
    }
}
