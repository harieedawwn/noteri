package vn.noteri.feature.backup.legacy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import vn.noteri.feature.backup.BackupCancelled
import vn.noteri.feature.backup.BackupError
import vn.noteri.feature.backup.BackupException
import vn.noteri.feature.backup.BackupProgress
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException

/** A blob entry (`p:`, `i:`, `a:`) copied to a temp file so a 200 MB backup never sits in memory. */
class LegacyBlob(val file: File, val mime: String)

/** Parsed v1 archive: [manifest], doc JSON strings by id and blobs by key (`p:<id>`…). */
class LegacyArchive(val manifest: JsonObject, val docJson: Map<String, String>, val blobs: Map<String, LegacyBlob>, val size: Long)

/**
 * Reader for the old web app's `.noteri` (docs/spec/data.md): 8-byte magic, then
 * `[kind u8][keyLen u16][mimeLen u16][size hi u32][size lo u32][key][mime][data]` until EOF; first `manifest`, last `end`.
 */
object LegacyReader {
    private val MAGIC = byteArrayOf('N'.code.toByte(), 'O'.code.toByte(), 'T'.code.toByte(), 'E'.code.toByte(), 'R'.code.toByte(), 'I'.code.toByte())
    private const val MAX_FORMAT = 1
    private const val HEADER = 13
    private const val BUF = 64 * 1024

    fun isLegacy(file: File): Boolean = runCatching {
        file.inputStream().use { s -> val h = ByteArray(MAGIC.size); s.read(h) == h.size && h.contentEquals(MAGIC) }
    }.getOrDefault(false)

    /** [skipBlobs]: only the manifest is wanted (the preview), so blob bodies are skipped instead of copied to disk. */
    fun read(file: File, tmp: File, progress: BackupProgress = BackupProgress.None, skipBlobs: Boolean = false): LegacyArchive {
        tmp.deleteRecursively(); tmp.mkdirs()
        try {
            DataInputStream(BufferedInputStream(file.inputStream(), BUF)).use { i ->
                val head = ByteArray(8)
                try { i.readFully(head) } catch (e: EOFException) { throw BackupException(BackupError.NotBackup, e) }
                if (!head.copyOf(MAGIC.size).contentEquals(MAGIC)) throw BackupException(BackupError.NotBackup)
                if ((head[6].toInt() and 0xff) > MAX_FORMAT) throw BackupException(BackupError.TooNew)
                return readEntries(i, file.length(), tmp, progress, skipBlobs)
            }
        } catch (e: BackupException) { tmp.deleteRecursively(); throw e }
        catch (e: BackupCancelled) { tmp.deleteRecursively(); throw e }
        catch (e: EOFException) { tmp.deleteRecursively(); throw BackupException(BackupError.Truncated, e) }
        catch (e: IOException) { tmp.deleteRecursively(); throw BackupException(BackupError.Failed, e) }
    }

    private fun readEntries(i: DataInputStream, total: Long, tmp: File, progress: BackupProgress, skipBlobs: Boolean): LegacyArchive {
        var pos = 8L
        var manifest: JsonObject? = null
        var end: JsonObject? = null
        val docs = HashMap<String, String>()
        val blobs = HashMap<String, LegacyBlob>()
        var entries = 0
        var n = 0
        while (pos < total) {
            progress.check()
            val hd = ByteArray(HEADER)
            if (total - pos < HEADER) throw BackupException(BackupError.Truncated)
            i.readFully(hd)
            val kind = hd[0].toInt() and 0xff
            val kl = ((hd[1].toInt() and 0xff) shl 8) or (hd[2].toInt() and 0xff)
            val ml = ((hd[3].toInt() and 0xff) shl 8) or (hd[4].toInt() and 0xff)
            val hi = u32(hd, 5); val lo = u32(hd, 9)
            val size = hi * 4294967296L + lo
            val dataStart = pos + HEADER + kl + ml
            if (dataStart + size > total || size < 0) throw BackupException(BackupError.Truncated)
            val km = ByteArray(kl + ml).also { i.readFully(it) }
            val key = String(km, 0, kl, Charsets.UTF_8)
            val mime = String(km, kl, ml, Charsets.UTF_8)
            when {
                kind == 0 || key == "manifest" || key == "end" -> {
                    if (size > MAX_JSON) throw BackupException(BackupError.Invalid)
                    val text = String(ByteArray(size.toInt()).also { i.readFully(it) }, Charsets.UTF_8)
                    when (key) {
                        "manifest" -> manifest = parseObj(text)
                        "end" -> end = parseObj(text)
                        else -> { docs[key.removePrefix("d:")] = text; entries++ }
                    }
                }
                skipBlobs -> { skip(i, size); entries++ }
                else -> {
                    val f = File(tmp, "b${n++}")
                    f.outputStream().use { o -> copy(i, o, size) }
                    blobs[key] = LegacyBlob(f, mime); entries++
                }
            }
            pos = dataStart + size
            progress.update(pos / total.toFloat(), "")
        }
        val m = manifest ?: throw BackupException(BackupError.Invalid)
        if (m["app"]?.jsonPrimitive?.content != "noteri" || m["docs"] !is JsonArray || m["folders"] !is JsonArray) throw BackupException(BackupError.Invalid)
        val declared = end?.get("n")?.jsonPrimitive?.intOrNull
        if (declared == null || declared != entries + 1) throw BackupException(BackupError.Incomplete)
        return LegacyArchive(m, docs, blobs, total)
    }

    private fun parseObj(s: String): JsonObject = try {
        Json.parseToJsonElement(s).jsonObject
    } catch (e: Exception) { throw BackupException(BackupError.Invalid, e) }

    private fun u32(b: ByteArray, o: Int): Long =
        ((b[o].toLong() and 0xff) shl 24) or ((b[o + 1].toLong() and 0xff) shl 16) or ((b[o + 2].toLong() and 0xff) shl 8) or (b[o + 3].toLong() and 0xff)

    private fun skip(i: DataInputStream, size: Long) {
        var left = size
        while (left > 0) {
            val r = i.skipBytes(minOf(left, Int.MAX_VALUE.toLong()).toInt())
            if (r <= 0) { if (i.read() < 0) throw EOFException(); left-- } else left -= r
        }
    }

    private fun copy(i: DataInputStream, o: java.io.OutputStream, size: Long) {
        val buf = ByteArray(BUF)
        var left = size
        while (left > 0) {
            val r = i.read(buf, 0, minOf(left, BUF.toLong()).toInt())
            if (r < 0) throw EOFException()
            o.write(buf, 0, r); left -= r
        }
    }

    private const val MAX_JSON = 256L * 1024 * 1024
}
