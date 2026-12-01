package vn.noteri.feature.pdf

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.PageEntity
import vn.noteri.core.data.db.toEntity
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.objects.ImageStore
import java.io.File
import java.util.UUID

/** Page size of a photo document: A4 width in points, height from the photo's aspect (the page IS the photo). */
object ImageGeom {
    const val PAGE_WIDTH_PT = 595f
    /** Long side of the stored photo; a little above the 2048 px of pictures placed on a page. */
    const val MAX_SIDE = 2400

    fun pageSize(pxW: Int, pxH: Int): Pair<Float, Float> =
        if (pxW <= 0 || pxH <= 0) PAGE_WIDTH_PT to PAGE_WIDTH_PT * PageGeom.A4_RATIO else PAGE_WIDTH_PT to PAGE_WIDTH_PT * pxH / pxW
}

/**
 * Photo documents (`DocKind.IMAGE`): one page whose background is `images/<fileId>.webp` ("image:<fileId>").
 * Imported legacy docs store the raw blob as `images/main` with no extension; [file] finds both.
 */
class ImageDocs(
    private val db: AppDatabase,
    private val files: DocFiles,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    /** Imports the picture behind [uri] as a new document. Null when the picture cannot be read. */
    suspend fun create(resolver: ContentResolver, uri: Uri, folderId: String?): Doc? = withContext(Dispatchers.IO) {
        val id = newId()
        try {
            val (fileId, px) = ImageStore(files, id, scope) {}.import(resolver, uri, ImageGeom.MAX_SIDE) ?: return@withContext null
            val (w, h) = ImageGeom.pageSize(px[0], px[1])
            val now = clock()
            val doc = Doc(id, folderId, DocKind.IMAGE, "", Paper(), 1, 0, db.docs().maxSort() + 1, now, now, now)
            db.withTransaction { db.docs().upsert(doc.toEntity()); db.pages().upsertAll(listOf(PageEntity(id, 0, w, h, "image:$fileId"))) }
            files.writeMeta(doc)
            doc
        } catch (e: Throwable) {
            withContext(NonCancellable) { files.deleteDoc(id) }
            throw e
        }
    }

    fun file(docId: String, fileId: String): File? {
        val dir = File(files.dir(docId), "images")
        return File(dir, "$fileId.webp").takeIf { it.exists() } ?: File(dir, fileId).takeIf { it.exists() }
    }

    /**
     * Geometry of a photo document. The page height always follows the real photo (legacy imports stored the
     * old ratio), so the picture is never stretched.
     */
    suspend fun loadPages(docId: String): List<PageGeom> = withContext(Dispatchers.IO) {
        db.pages().forDoc(docId).map { row ->
            val g = PageGeom.fromBackground(row.widthPt, row.heightPt, row.background, row.index)
            val f = g.image?.let { file(docId, it) } ?: return@map g
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            val (w, h) = ImageGeom.pageSize(o.outWidth, o.outHeight)
            if (o.outWidth > 0) g.copy(widthPt = w, heightPt = h) else g
        }
    }

    /** The photo decoded to at most [maxSide] px on its long side; null if missing or unreadable. */
    fun decode(docId: String, fileId: String, maxSide: Int = ImageGeom.MAX_SIDE): Bitmap? = runCatching {
        val f = file(docId, fileId) ?: return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    /** The photo as a [widthPx]-wide bitmap (export, cover). */
    fun render(docId: String, fileId: String, widthPx: Int): Bitmap? {
        val src = decode(docId, fileId) ?: return null
        val h = (widthPx.toLong() * src.height / src.width).toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, null, RectF(0f, 0f, widthPx.toFloat(), h.toFloat()), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        src.recycle()
        return out
    }

    /** Library cover: the photo of page 0, [widthPx] wide. */
    suspend fun renderCover(docId: String, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val g = db.pages().forDoc(docId).firstOrNull()?.let { PageGeom.fromBackground(it.widthPt, it.heightPt, it.background, it.index) }
        g?.image?.let { render(docId, it, widthPx) }
    }
}
