package vn.noteri.feature.pdf

import android.content.Context
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.io.File

/**
 * Picks the PDF engine. The platform PdfRenderer is the default: it opens in milliseconds and cannot hang. androidx.pdf
 * (sandboxed document service) is only a fallback for files PdfRenderer rejects; it is cancellable and gives up after
 * [FALLBACK_TIMEOUT_MS], because the service can fail to bind and then never answer. A password error is final.
 */
object PdfEngines {
    const val FALLBACK_TIMEOUT_MS = 4_000L

    fun forContext(context: Context): PdfOpener {
        val app = context.applicationContext
        return PdfOpener { file -> open(file, PlatformPdfSource::open, { AndroidxPdfSource.open(app, it) }) }
    }

    /** Engine selection with injectable engines (unit tests). */
    suspend fun open(
        file: File,
        platform: (File) -> PdfSource,
        fallback: suspend (File) -> PdfSource,
        timeoutMs: Long = FALLBACK_TIMEOUT_MS,
    ): PdfSource {
        val first = try {
            return platform(file)
        } catch (e: PdfOpenException) {
            if (e.passwordProtected) throw e
            e
        } catch (e: Exception) {
            PdfOpenException(false, e)
        }
        try {
            return withTimeout(timeoutMs) { fallback(file) }
        } catch (e: PdfOpenException) {
            throw if (e.passwordProtected) e else first
        } catch (_: TimeoutCancellationException) {
            throw first
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            throw first
        }
    }
}
