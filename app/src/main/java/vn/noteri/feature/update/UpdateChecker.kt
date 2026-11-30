package vn.noteri.feature.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Fetches update.json. The only network call of the app besides the APK/hero download that follows it. */
object UpdateChecker {
    const val URL = "https://github.com/harieedawwn/noteri/releases/download/app/update.json"
    private const val TIMEOUT_MS = 10_000

    /** Raw JSON text or null on any failure (offline, 404, timeout). */
    suspend fun fetch(): String? = withContext(Dispatchers.IO) {
        try {
            val c = URL(URL).openConnection() as HttpURLConnection
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            try {
                if (c.responseCode != 200) null else c.inputStream.bufferedReader().use { it.readText() }
            } finally {
                c.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }
}
