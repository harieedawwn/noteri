package vn.noteri.feature.pdf

import androidx.compose.runtime.Immutable

/**
 * One page of a PDF document: the PDF page size in points and which PDF page is its background
 * ([src] = -1 for a blank page the user inserted). Photo documents use [image] (file id under `images/`) instead.
 * Stored in Room as `pages` rows ("pdf:<n>" / "image:<fileId>" / "paper").
 */
@Immutable
data class PageGeom(val widthPt: Float, val heightPt: Float, val src: Int, val image: String? = null) {
    val blank get() = src < 0

    /** Height of the page when laid out [worldWidth] wide, like every page of the editor column. */
    fun worldHeight(worldWidth: Float): Float =
        if (widthPt <= 0f || heightPt <= 0f) worldWidth * A4_RATIO else worldWidth * heightPt / widthPt

    fun background() = if (blank) "paper" else if (image != null) "image:$image" else "pdf:$src"

    companion object {
        const val A4_RATIO = 297f / 210f

        fun fromBackground(w: Float, h: Float, bg: String, index: Int): PageGeom =
            if (bg.startsWith("image:")) PageGeom(w, h, index, bg.removePrefix("image:"))
            else PageGeom(w, h, if (bg.startsWith("pdf:")) bg.removePrefix("pdf:").toIntOrNull() ?: index else -1)
    }
}
