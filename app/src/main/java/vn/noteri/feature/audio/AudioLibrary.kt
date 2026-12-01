package vn.noteri.feature.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Turns recordings and imported files into AUDIO docs (`docs/<id>/audio/clip.<ext>` + `info.json`). */
class AudioLibrary(
    private val context: Context,
    private val library: LibraryRepository,
    private val files: DocFiles,
    private val cacheDir: File = context.cacheDir,
) {
    /** Fresh temp file for [AudioRecorder.start]; same filesystem as the final location is not needed (we copy). */
    fun tempFile() = File(File(cacheDir, "rec").apply { mkdirs() }, "rec-${System.nanoTime()}.m4a")

    suspend fun saveRecording(r: Recording, folderId: String?, name: String? = null): String = withContext(Dispatchers.IO) {
        val doc = library.createDoc(DocKind.AUDIO, name?.takeIf { it.isNotBlank() } ?: stamp(), Paper(), folderId)
        val dir = files.dir(doc.id)
        val dst = AudioFiles.clip(dir, "m4a").also { it.parentFile?.mkdirs() }
        r.file.copyTo(dst, overwrite = true); r.file.delete()
        AudioFiles.writeInfo(dir, AudioInfo(r.durMs, r.wave, "m4a"))
        doc.id
    }

    /** Imports an audio file picked with SAF. Returns the new doc id, or null when the file cannot be read as audio. */
    suspend fun import(uri: Uri, folderId: String?): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val display = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        val ext = AudioFiles.extFor(resolver.getType(uri), display)
        val tmp = File(cacheDir, "import-${System.nanoTime()}.$ext")
        try {
            resolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } } ?: return@withContext null
            val dur = durationOf(tmp) ?: return@withContext null
            val wave = waveOf(tmp)
            val doc = library.createDoc(DocKind.AUDIO, display?.substringBeforeLast('.').orEmpty().ifBlank { stamp() }, Paper(), folderId)
            val dir = files.dir(doc.id)
            val dst = AudioFiles.clip(dir, ext).also { it.parentFile?.mkdirs() }
            tmp.copyTo(dst, overwrite = true)
            AudioFiles.writeInfo(dir, AudioInfo(dur, wave, ext))
            doc.id
        } finally { tmp.delete() }
    }

    private fun durationOf(f: File): Long? = runCatching {
        MediaMetadataRetriever().let { m ->
            try { m.setDataSource(f.path); m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() }
            finally { m.release() }
        }
    }.getOrNull()?.takeIf { it > 0 }

    /** Cheap waveform for imports: byte activity of [AudioFiles.BARS] slices (the old app did the same). */
    private fun waveOf(f: File): List<Int> = runCatching {
        java.io.RandomAccessFile(f, "r").use { r ->
            val n = AudioFiles.BARS
            val out = ArrayList<Float>(n)
            val buf = ByteArray(512)
            for (i in 0 until n) {
                r.seek(r.length() * i / n)
                val read = r.read(buf)
                var s = 0f
                for (k in 0 until maxOf(read, 0)) s += kotlin.math.abs((buf[k].toInt() and 0xff) - 128)
                out += s / maxOf(read, 1)
            }
            Waveform.normalize(out)
        }
    }.getOrDefault(List(AudioFiles.BARS) { 14 })

    private fun stamp(): String = SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale("vi", "VN")).format(Date())
}
