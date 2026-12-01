package vn.noteri.feature.pdf

import android.content.Context
import java.io.File

/**
 * Picks the PDF engine: androidx.pdf (sandboxed document service) first, the platform PdfRenderer when the service is
 * unavailable or fails to open the file. A password error is final: the fallback would report the same.
 */
object PdfEngines {
    fun forContext(context: Context): PdfOpener {
        val app = context.applicationContext
        return PdfOpener { file -> open(app, file) }
    }

    private fun open(context: Context, file: File): PdfSource {
        try {
            return AndroidxPdfSource.open(context, file)
        } catch (e: PdfOpenException) {
            if (e.passwordProtected) throw e
        } catch (_: Throwable) {
            // service missing, binding refused, API drift: PdfRenderer handles it
        }
        return PlatformPdfSource.open(file)
    }
}
