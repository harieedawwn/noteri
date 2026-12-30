package vn.noteri.feature.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.AppContainer
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.PageInk
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.PagePaper
import vn.noteri.feature.library.thumbs.InkThumbnails
import vn.noteri.feature.library.thumbs.PaperThumbnails
import vn.noteri.feature.library.thumbs.ThumbCache
import vn.noteri.feature.library.thumbs.rememberCover
import java.io.ByteArrayOutputStream
import java.io.File

/** Library cover of a PDF: page 0 of the PDF with its ink on top, cached in `thumbs/<docId>.webp` like notebooks. */
object PdfThumbnails {
    @Composable
    fun Thumbnail(c: AppContainer, doc: Doc, modifier: Modifier) {
        val b = rememberCover(doc) { load(c, doc) }
        if (b == null) PaperThumbnails.Thumbnail(doc, modifier)
        else Box(modifier.aspectRatio(doc.paper.aspect)) {
            // Covers sit in A4-shaped cells; other page shapes are cropped from the top.
            Image(b, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop,
                alignment = if (doc.kind == DocKind.IMAGE) Alignment.Center else Alignment.TopCenter)
        }
    }

    private suspend fun load(c: AppContainer, doc: Doc): ImageBitmap? = withContext(ThumbCache.decoders) {
        val f = InkThumbnails.file(c, doc.id)
        if (f.exists() && f.lastModified() >= doc.updatedAt) {
            BitmapFactory.decodeFile(f.path)?.let { return@withContext ThumbCache.put(doc.id, it, f) }
        }
        // The first page may have become one with its own paper (the PDF page before it was deleted).
        val objects = c.pages.readObjectBytes(doc.id, 1).firstOrNull()?.let { ObjectCodec.decode(it).objects }.orEmpty()
        val ink = c.pages.read(doc.id, 0)
        (if (PagePaper.own(objects) != null) InkThumbnails.write(c, doc, ink, objects) else write(c, doc, ink, f, WIDTH_PX, QUALITY))?.let { ThumbCache.put(doc.id, it, f) }
    }

    /** Renders page 0 (PDF + ink) into [file]. Returns null when the PDF cannot be rendered. */
    suspend fun write(c: AppContainer, doc: Doc, ink: PageInk, file: File, widthPx: Int, quality: Int): Bitmap? =
        withContext(ThumbCache.renderers) {
            val bmp = (if (doc.kind == DocKind.IMAGE) c.imageDocs.renderCover(doc.id, widthPx) else c.pdf.renderCover(doc.id, widthPx))
                ?: return@withContext null
            if (!ink.isEmpty) {
                val s = bmp.width / PageLayout.PAGE_W
                val m = Matrix().apply { setScale(s, s) }
                val canvas = Canvas(bmp)
                canvas.concat(m)
                PageRenderer().draw(canvas, doc.paper, PageLayout.PAGE_W, bmp.height / s, ink.strokes, m, withPaper = false)
            }
            val out = ByteArrayOutputStream()
            @Suppress("DEPRECATION")
            val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
            bmp.compress(fmt, quality, out)
            withContext(Dispatchers.IO) { c.docFiles.writeAtomic(file, out.toByteArray()) }
            bmp
        }

    private const val WIDTH_PX = 480
    private const val QUALITY = 88
}
