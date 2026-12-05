package vn.noteri.feature.pdf

import android.graphics.Bitmap
import java.io.File

/** Page size in points (1/72 in), straight from the PDF. */
data class PdfPageSize(val widthPt: Float, val heightPt: Float)

/** Why a PDF could not be opened; both map to the same user-facing error sheet. */
class PdfOpenException(val passwordProtected: Boolean, cause: Throwable? = null) : Exception(cause)

/**
 * One open PDF. Implementations serialise their own native calls, so any coroutine may call [render]; a call that
 * is cancelled before it reaches the native layer costs nothing.
 */
interface PdfSource : AutoCloseable {
    val pageCount: Int

    /** Sizes of every page. Costs one native call per page: never on the import path or during scrolling. */
    suspend fun pageSizes(): List<PdfPageSize>

    /** Size of one page. Import reads only page 0; the rest are read once, lazily, when the editor opens. */
    suspend fun pageSize(index: Int): PdfPageSize = pageSizes()[index]

    /**
     * Renders [page] into [out] (cleared to white first) at [scale] px per point, with the page's top-left shifted
     * to (-[ox], -[oy]) so a tile of a big page can be drawn into a small bitmap.
     */
    suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int)
}

/** Opens a PDF file; throws [PdfOpenException] for broken or password-protected files. Cancellable. */
fun interface PdfOpener {
    suspend fun open(file: File): PdfSource
}
