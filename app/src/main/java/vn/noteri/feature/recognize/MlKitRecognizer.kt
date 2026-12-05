package vn.noteri.feature.recognize

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.google.mlkit.vision.digitalink.RecognitionContext
import com.google.mlkit.vision.digitalink.WritingArea
import kotlinx.coroutines.suspendCancellableCoroutine
import vn.noteri.core.model.InkStroke
import kotlin.coroutines.resume

/**
 * ML Kit Digital Ink Recognition, on-device. Vietnamese ("vi") when the model list has it, otherwise English
 * (search ignores diacritics anyway). The model is downloaded once, only after the user agreed.
 */
class MlKitRecognizer : Recognizer {
    private val model: DigitalInkRecognitionModel? by lazy {
        val id = listOf("vi", "vi-VN", "en-US").firstNotNullOfOrNull { tag ->
            runCatching { DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag) }.getOrNull()
        }
        id?.let { DigitalInkRecognitionModel.builder(it).build() }
    }
    private var client: DigitalInkRecognizer? = null
    private val manager get() = RemoteModelManager.getInstance()

    override suspend fun modelReady(): Boolean {
        val m = model ?: return false
        return runCatching { manager.isModelDownloaded(m).await() }.getOrDefault(false)
    }

    override suspend fun downloadModel(): Boolean {
        val m = model ?: return false
        return runCatching { manager.download(m, DownloadConditions.Builder().build()).await(); true }.getOrDefault(false)
    }

    override suspend fun recognizeLine(strokes: List<InkStroke>, width: Float, height: Float): String {
        val m = model ?: return ""
        val c = client ?: DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(m).build()).also { client = it }
        val ink = Ink.builder()
        var clock = 0L
        // The writing area is the line's own box, so points must be relative to its top-left corner, not to the page.
        val ox = strokes.minOfOrNull { it.bounds[0] } ?: 0f
        val oy = strokes.minOfOrNull { it.bounds[1] } ?: 0f
        for (s in strokes) {
            val sb = Ink.Stroke.builder()
            for (i in 0 until s.count) sb.addPoint(Ink.Point.create(s.x(i) - ox, s.y(i) - oy, clock + s.t(i).toLong()))
            ink.addStroke(sb.build())
            clock += (if (s.count > 0) s.t(s.count - 1).toLong() else 0L) + 150
        }
        val ctx = RecognitionContext.builder().setWritingArea(WritingArea(width, height)).build()
        val result = runCatching { c.recognize(ink.build(), ctx).await() }.getOrNull() ?: return ""
        return result.candidates.firstOrNull()?.text.orEmpty()
    }

    fun close() { client?.close(); client = null }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { e -> if (cont.isActive) cont.resumeWith(Result.failure(e)) }
}
