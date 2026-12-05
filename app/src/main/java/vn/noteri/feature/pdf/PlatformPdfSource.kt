package vn.noteri.feature.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/** [PdfSource] on the platform [PdfRenderer], which allows one open page at a time: every call runs on one thread. */
class PlatformPdfSource private constructor(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) : PdfSource {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "pdf-render").apply { isDaemon = true } }
    private val thread = executor.asCoroutineDispatcher()
    private val matrix = Matrix()
    @Volatile private var closed = false

    override val pageCount: Int = renderer.pageCount

    override suspend fun pageSizes(): List<PdfPageSize> = withContext(thread) {
        List(pageCount) { i ->
            ensureActive()
            renderer.openPage(i).use { PdfPageSize(it.width.toFloat(), it.height.toFloat()) }
        }
    }

    override suspend fun pageSize(index: Int): PdfPageSize = withContext(thread) {
        renderer.openPage(index).use { PdfPageSize(it.width.toFloat(), it.height.toFloat()) }
    }

    override suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int) {
        withContext(thread) {
            ensureActive()
            if (closed) return@withContext
            out.eraseColor(Color.WHITE)
            matrix.setScale(scale, scale)
            matrix.postTranslate(-ox.toFloat(), -oy.toFloat())
            renderer.openPage(page).use { it.render(out, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        // Closing on the render thread waits for a render in flight instead of racing it.
        executor.execute {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
        executor.shutdown()
    }

    companion object {
        fun open(file: File): PlatformPdfSource {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(pfd)
                if (r.pageCount <= 0) { r.close(); throw IOException("no pages") }
                return PlatformPdfSource(pfd, r)
            } catch (e: SecurityException) {
                runCatching { pfd?.close() }
                throw PdfOpenException(passwordProtected = true, cause = e)
            } catch (e: IOException) {
                runCatching { pfd?.close() }
                throw PdfOpenException(passwordProtected = false, cause = e)
            } catch (e: RuntimeException) {
                runCatching { pfd?.close() }
                throw PdfOpenException(passwordProtected = false, cause = e)
            }
        }
    }
}
