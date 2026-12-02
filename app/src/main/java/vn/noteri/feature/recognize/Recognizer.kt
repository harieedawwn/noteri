package vn.noteri.feature.recognize

import vn.noteri.core.model.InkStroke

/** Turns the strokes of one handwritten line into text. The real one is [MlKitRecognizer]; tests feed a fake. */
interface Recognizer {
    /** Is the language model already on the device? */
    suspend fun modelReady(): Boolean

    /** Downloads the model (~20 MB, the app's only other network use). False when it failed (offline…). */
    suspend fun downloadModel(): Boolean

    /** [strokes] are one line, in page points; [width]/[height] is the writing area. Empty string = nothing readable. */
    suspend fun recognizeLine(strokes: List<InkStroke>, width: Float, height: Float): String
}

/** Used when the setting is off and in previews. */
object NoRecognizer : Recognizer {
    override suspend fun modelReady() = false
    override suspend fun downloadModel() = false
    override suspend fun recognizeLine(strokes: List<InkStroke>, width: Float, height: Float) = ""
}
