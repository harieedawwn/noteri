package vn.noteri.feature.library.thumbs

import kotlinx.coroutines.launch
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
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
import vn.noteri.feature.pdf.PdfThumbnails
import java.io.ByteArrayOutputStream
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.PagePaper
import java.io.File

/**
 * Real page covers: page 0 rendered by the shared [PageRenderer] into `thumbs/<docId>.webp`, re-rendered when the
 * editor closes. Docs without a cached cover are rendered once on first show; empty pages use [PaperThumbnails].
 */
class InkThumbnails(private val c: AppContainer) : ThumbnailProvider {
    private val notes = android.util.LruCache<String, Pair<Long, List<vn.noteri.feature.notes.NoteLine>>>(NOTES)

    override fun note(doc: Doc): List<vn.noteri.feature.notes.NoteLine>? {
        notes.get(doc.id)?.let { if (it.first == doc.updatedAt) return it.second }
        if (!c.notes.isTyped(doc.id)) return null
        return vn.noteri.feature.notes.NoteText.lines(c.notes.readNow(doc.id).trimEnd()).also { notes.put(doc.id, doc.updatedAt to it) }
    }

    override fun toggleNote(doc: Doc, line: Int) { c.appScope.launch { c.notes.toggle(doc.id, line) } }

    @Composable
    override fun Thumbnail(doc: Doc, modifier: Modifier) {
        if (doc.kind == DocKind.NOTE && c.notes.isTyped(doc.id)) return PaperThumbnails.Thumbnail(doc, modifier)
        if (doc.kind == DocKind.PDF || doc.kind == DocKind.IMAGE) return PdfThumbnails.Thumbnail(c, doc, modifier)
        if (doc.kind == DocKind.TEXT) return vn.noteri.feature.text.TextCover.Thumbnail(c, doc, modifier)
        if (doc.kind != DocKind.NOTEBOOK && doc.kind != DocKind.NOTE) return PaperThumbnails.Thumbnail(doc, modifier)
        val b = rememberCover(doc) { load(c, doc) }
        if (b == null) PaperThumbnails.Thumbnail(doc, modifier)
        else Image(b, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = modifier.aspectRatio(doc.paper.aspect))
    }

    companion object {
        private const val WIDTH_PX = 480
        private const val NOTES = 200
        private const val QUALITY = 88

        fun file(c: AppContainer, docId: String) = File(c.context.filesDir, "thumbs/$docId.webp")

        /**
         * Call with the bitmap just written, right before the library row is stamped: marks the cover as the newer of the
         * two and keeps it in memory, so the library shows it at once and does not render page 0 a second time.
         */
        fun publish(c: AppContainer, docId: String, bmp: Bitmap?) {
            val f = file(c, docId)
            if (bmp == null || !f.setLastModified(System.currentTimeMillis() + ROW_WRITE_MS)) return
            ThumbCache.put(docId, bmp, f)
        }
        private const val ROW_WRITE_MS = 2_000L

        fun exists(c: AppContainer, docId: String) = file(c, docId).exists()

        private suspend fun load(c: AppContainer, doc: Doc): ImageBitmap? = withContext(ThumbCache.decoders) {
            val f = file(c, doc.id)
            if (f.exists() && f.lastModified() >= doc.updatedAt) {
                BitmapFactory.decodeFile(f.path)?.let { return@withContext ThumbCache.put(doc.id, it, f) }
            }
            val ink = c.pages.read(doc.id, 0)
            val objects = c.pages.readObjectBytes(doc.id, 1).firstOrNull()?.let { ObjectCodec.decode(it).objects }.orEmpty()
            if (ink.isEmpty && objects.isEmpty()) return@withContext null
            write(c, doc, ink, objects)?.let { ThumbCache.put(doc.id, it, f) }
        }

        /** Renders page 0 and stores it atomically. Returns the bitmap, or null for an empty page. */
        suspend fun write(c: AppContainer, doc: Doc, page0: PageInk, objects: List<PageObject> = emptyList()): Bitmap? = withContext(ThumbCache.renderers) {
            val f = file(c, doc.id)
            val own = PagePaper.own(objects)
            if (own == null && (doc.kind == DocKind.PDF || doc.kind == DocKind.IMAGE)) return@withContext PdfThumbnails.write(c, doc, page0, f, WIDTH_PX, QUALITY)
            if (page0.isEmpty && objects.isEmpty()) { f.delete(); ThumbCache.remove(doc.id); return@withContext null }
            val w = PageLayout.PAGE_W
            val h = w / (own ?: doc.paper).aspect
            val bmp = PageRenderer().renderBitmap(doc.paper, w, h, page0.strokes, WIDTH_PX, objects = objects)
            val out = ByteArrayOutputStream()
            @Suppress("DEPRECATION")
            val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
            bmp.compress(fmt, QUALITY, out)
            withContext(Dispatchers.IO) { c.docFiles.writeAtomic(f, out.toByteArray()) }
            bmp
        }
    }
}
