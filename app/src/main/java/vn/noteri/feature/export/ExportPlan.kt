package vn.noteri.feature.export

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.pdf.PageGeom
import kotlin.math.max
import kotlin.math.min

enum class ExportFormat { PDF, PNG }
enum class ExportScope { CURRENT, RANGE, ALL }

/** What the user picked in the export sheet. [from]/[to] are 0-based and inclusive. */
data class ExportOptions(
    val format: ExportFormat = ExportFormat.PDF,
    val scope: ExportScope = ExportScope.CURRENT,
    val from: Int = 0,
    val to: Int = 0,
    val includeOutside: Boolean = false,
    /** PDF documents only: skip pages without ink or objects. */
    val onlyAnnotated: Boolean = false,
    /** "Có băng": keep the strips of tape. Off, the file shows what they cover. */
    val tape: Boolean = false,
)

/** One page to write: its frame in page-local points (world units) and the output size in PDF points. */
data class PlannedPage(
    val index: Int,
    val frameLeft: Float, val frameTop: Float, val frameRight: Float, val frameBottom: Float,
    /** Output scale: output points per world unit. */
    val scale: Float,
    /** PDF source page to draw underneath, or -1. */
    val pdfSrc: Int,
    /** Page size in world units (frame ⊇ page when content outside is included). */
    val worldW: Float, val worldH: Float,
) {
    val outW get() = ((frameRight - frameLeft) * scale).toInt().coerceAtLeast(1)
    val outH get() = ((frameBottom - frameTop) * scale).toInt().coerceAtLeast(1)
}

object ExportPlan {
    /** Pages (0-based) the scope selects, clamped to the document. */
    fun pages(o: ExportOptions, current: Int, count: Int): List<Int> {
        if (count <= 0) return emptyList()
        return when (o.scope) {
            ExportScope.CURRENT -> listOf(current.coerceIn(0, count - 1))
            ExportScope.ALL -> (0 until count).toList()
            ExportScope.RANGE -> {
                val a = o.from.coerceIn(0, count - 1); val b = o.to.coerceIn(0, count - 1)
                (min(a, b)..max(a, b)).toList()
            }
        }
    }

    /** Size of a page in world units (width is always [PageLayout.PAGE_W]). */
    fun worldSize(paper: Paper, geom: PageGeom?): Pair<Float, Float> {
        val w = PageLayout.PAGE_W
        return w to (geom?.worldHeight(w) ?: (w / paper.aspect))
    }

    /**
     * Plans one page. With [includeOutside], or on infinite paper, the frame grows to cover every stroke and object
     * (plus a small margin) so nothing drawn past the page edge is cut off.
     */
    fun page(
        index: Int, paper: Paper, geom: PageGeom?, strokes: List<InkStroke>, objects: List<PageObject>, includeOutside: Boolean,
    ): PlannedPage {
        val (w, h) = worldSize(paper, geom)
        // [paper] is the page's own one when it brings one.
        var l = 0f; var t = 0f; var r = w; var b = h
        if (includeOutside || paper.size == PaperSize.INFINITE) {
            val q = FloatArray(4)
            for (s in strokes) { val bb = s.bounds; l = min(l, bb[0] - MARGIN); t = min(t, bb[1] - MARGIN); r = max(r, bb[2] + MARGIN); b = max(b, bb[3] + MARGIN) }
            for (o in objects) { if (o.ofPage) continue; o.bounds(q); l = min(l, q[0] - MARGIN); t = min(t, q[1] - MARGIN); r = max(r, q[2] + MARGIN); b = max(b, q[3] + MARGIN) }
            if (paper.size == PaperSize.INFINITE && !includeOutside) { l = 0f; r = w; t = 0f }
        }
        // PDF pages keep their own point size; notebook pages use world units as points (595 ≈ A4).
        val scale = if (geom != null && !geom.blank && geom.widthPt > 0f) geom.widthPt / w else 1f
        return PlannedPage(index, l, t, r, b, scale, geom?.src ?: -1, w, h)
    }

    private const val MARGIN = 12f
}
