package vn.noteri.feature.pdf

import java.io.File

/**
 * Picks the PDF engine. [PlatformPdfSource] (PdfRenderer) is the only engine so far; an androidx.pdf based
 * [PdfSource] plugs in here once the beta artifact is added to the catalog (see docs/phases/P06-pdf.md).
 */
object PdfEngines : PdfOpener {
    override fun open(file: File): PdfSource = PlatformPdfSource.open(file)
}
