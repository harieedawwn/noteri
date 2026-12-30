package vn.noteri.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.AppContainer
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.library.thumbs.InkThumbnails
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Page bitmaps for Page/Sticky widgets and the peek popup, drawn by the shared [PageRenderer] and cached in
 * `cacheDir/widget/<id>_<w>x<h>_<page>_<docUpdatedAt>.webp` — a resize, a page change or an edit makes a new name,
 * and the older files of that widget are removed.
 */
object PageBitmaps {
    data class Result(val bitmap: Bitmap, val doc: Doc)

    fun cacheFile(context: Context, widgetId: Int, size: WidgetBitmapSize.Size, page: Int, updatedAt: Long) =
        File(context.cacheDir, "widget/${widgetId}_${size.w}x${size.h}_${page}_$updatedAt.webp")

    /** Null when the doc is gone or has no renderable page. [maxPixels] is the share of the screen budget for this widget. */
    suspend fun load(c: AppContainer, widgetId: Int, docId: String, page: Int, boxW: Int, boxH: Int, maxPixels: Long): Result? = withContext(Dispatchers.Default) {
        val doc = c.library.getDoc(docId)?.takeIf { it.deletedAt == null } ?: return@withContext null
        val p = page.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        val size = WidgetBitmapSize.fit(boxW, boxH, doc.paper.aspect, maxPixels)
        val f = cacheFile(c.context, widgetId, size, p, doc.updatedAt)
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.let { return@withContext Result(it, doc) }
        val bmp = render(c, doc, p, size) ?: return@withContext null
        withContext(Dispatchers.IO) {
            f.parentFile?.listFiles { x -> x.name.startsWith("${widgetId}_") }?.forEach { it.delete() }
            val out = ByteArrayOutputStream()
            @Suppress("DEPRECATION")
            bmp.compress(if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP, 90, out)
            runCatching { c.docFiles.writeAtomic(f, out.toByteArray()) }
        }
        Result(bmp, doc)
    }

    private suspend fun render(c: AppContainer, doc: Doc, page: Int, size: WidgetBitmapSize.Size): Bitmap? {
        // PDF pages are not re-rasterised here: the cover thumbnail stands in.
        if (doc.kind == DocKind.PDF) return InkThumbnails.file(c, doc.id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        if (doc.kind != DocKind.NOTEBOOK && doc.kind != DocKind.NOTE) return null
        val ink = c.pages.read(doc.id, page)
        val objects = c.pages.readObjectBytes(doc.id, page + 1).getOrNull(page)?.let { ObjectCodec.decode(it).objects }.orEmpty()
        val w = PageLayout.PAGE_W
        val h = w / (vn.noteri.feature.editor.objects.PagePaper.own(objects) ?: doc.paper).aspect
        return PageRenderer().renderBitmap(doc.paper, w, h, ink.strokes, size.w, objects = objects)
    }

    fun clear(context: Context, widgetId: Int) {
        File(context.cacheDir, "widget").listFiles { x -> x.name.startsWith("${widgetId}_") }?.forEach { it.delete() }
    }
}
