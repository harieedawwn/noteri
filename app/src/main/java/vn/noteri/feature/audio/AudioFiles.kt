package vn.noteri.feature.audio

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** `docs/<id>/audio/info.json` next to `clip.<ext>`: length and the downsampled waveform (bar heights 10..100). */
@Serializable
data class AudioInfo(val durMs: Long, val wave: List<Int>, val ext: String = "m4a")

object AudioFiles {
    const val BARS = 48
    private val json = Json { ignoreUnknownKeys = true }

    fun clip(docDir: File, ext: String) = File(docDir, "audio/clip.$ext")
    fun clip(docDir: File, info: AudioInfo) = clip(docDir, info.ext)
    fun infoFile(docDir: File) = File(docDir, "audio/info.json")

    fun readInfo(docDir: File): AudioInfo? = runCatching { json.decodeFromString<AudioInfo>(infoFile(docDir).readText()) }.getOrNull()

    fun writeInfo(docDir: File, info: AudioInfo) {
        val f = infoFile(docDir)
        f.parentFile?.mkdirs()
        val tmp = File(f.path + ".tmp")
        tmp.writeText(json.encodeToString(info))
        if (!tmp.renameTo(f)) { f.delete(); check(tmp.renameTo(f)) { "rename failed" } }
    }

    /** File extension for a MIME type (imports and legacy clips); anything unknown plays as m4a. */
    fun extFor(mime: String?, name: String? = null): String {
        val m = mime?.lowercase().orEmpty()
        return when {
            "webm" in m -> "webm"; "ogg" in m || "opus" in m -> "ogg"; "mpeg" in m || "mp3" in m -> "mp3"
            "wav" in m -> "wav"; "mp4" in m || "m4a" in m || "aac" in m -> "m4a"
            else -> name?.substringAfterLast('.', "")?.lowercase()?.takeIf { it in KNOWN } ?: "m4a"
        }
    }

    private val KNOWN = setOf("m4a", "mp3", "wav", "ogg", "webm", "aac", "3gp")
}
