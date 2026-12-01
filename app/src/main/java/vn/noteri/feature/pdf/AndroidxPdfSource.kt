package vn.noteri.feature.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.util.Size
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPasswordException
import androidx.pdf.SandboxedPdfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

/** [PdfSource] on androidx.pdf: PDFium runs in a sandboxed service, so a hostile file cannot take the app down. */
class AndroidxPdfSource private constructor(private val doc: PdfDocument) : PdfSource {
    @Volatile private var closed = false
    private val canvas = Canvas()

    override val pageCount: Int = doc.pageCount

    override suspend fun pageSizes(): List<PdfPageSize> =
        doc.getPageInfos(0 until pageCount).map { PdfPageSize(it.width.toFloat(), it.height.toFloat()) }

    override suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int) = withContext(Dispatchers.Default) {
        ensureActive()
        if (closed) return@withContext
        out.eraseColor(Color.WHITE)
        val info = doc.getPageInfo(page)
        val full = Size(ceil(info.width * scale).toInt().coerceAtLeast(1), ceil(info.height * scale).toInt().coerceAtLeast(1))
        val region = Rect(ox, oy, minOf(ox + out.width, full.width), minOf(oy + out.height, full.height))
        if (region.width() <= 0 || region.height() <= 0) return@withContext
        doc.getPageBitmapSource(page).use { src ->
            val tile = src.getBitmap(full, region)
            ensureActive()
            synchronized(canvas) {
                canvas.setBitmap(out)
                canvas.drawBitmap(tile, 0f, 0f, null)
                canvas.setBitmap(null)
            }
            if (tile !== out) tile.recycle()
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { doc.close() }
    }

    companion object {
        /** Blocks until the sandbox has opened [file]; call off the main thread. */
        fun open(context: Context, file: File): AndroidxPdfSource {
            val doc = try {
                runBlocking { SandboxedPdfLoader(context, Dispatchers.IO).openDocument(Uri.fromFile(file), null) }
            } catch (e: PdfPasswordException) {
                throw PdfOpenException(passwordProtected = true, cause = e)
            }
            if (doc.pageCount <= 0) { doc.close(); throw PdfOpenException(false) }
            return AndroidxPdfSource(doc)
        }
    }
}
