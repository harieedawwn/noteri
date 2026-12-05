package vn.noteri.feature.calibrate

import vn.noteri.core.model.OffsetSample
import vn.noteri.core.model.PenOffset
import vn.noteri.core.model.PenOffsetFit
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.hypot

/**
 * Five-target calibration (docs/spec/ink.md): targets in board px (relative to the board, not the screen), one active at a time. A second tap close to
 * the target just measured, shortly after, is averaged into it instead of counting for the next one.
 */
class CalibrationSession(private val targets: List<Pair<Float, Float>>, private val nearPx: Float) {
    private val hits = Array(targets.size) { mutableListOf<Pair<Float, Float>>() }
    private var lastAt = 0L
    var active = 0; private set

    val done get() = active >= targets.size
    val measured get() = active.coerceAtMost(targets.size)
    fun hitsFor(i: Int): List<Pair<Float, Float>> = hits[i]

    fun tap(x: Float, y: Float, now: Long) {
        val prev = active - 1
        if (prev >= 0 && now - lastAt <= REPEAT_MS && hits[prev].size < 2 &&
            hypot(x - targets[prev].first, y - targets[prev].second) <= nearPx * 2) {
            hits[prev] += x to y
        } else if (!done) {
            hits[active] += x to y
            active++
        }
        lastAt = now
    }

    fun reset() { hits.forEach { it.clear() }; active = 0; lastAt = 0L }

    /** [ox]/[oy]: where the board is in the window now. The session itself works in board coordinates, so scrolling cannot lose taps. */
    fun samples(ox: Float = 0f, oy: Float = 0f): List<OffsetSample> = targets.indices.filter { hits[it].isNotEmpty() }.map { i ->
        val h = hits[i]
        OffsetSample(h.map { it.first }.average().toFloat() + ox, h.map { it.second }.average().toFloat() + oy, targets[i].first + ox, targets[i].second + oy)
    }

    fun fit(ox: Float = 0f, oy: Float = 0f): PenOffset = PenOffsetFit.fit(samples(ox, oy))

    companion object {
        const val REPEAT_MS = 800L

        /** Target centres as fractions of the board (4 near the corners + centre, like the preview). */
        val LAYOUT = listOf(0.17f to 0.25f, 0.83f to 0.25f, 0.5f to 0.53f, 0.17f to 0.84f, 0.83f to 0.84f)

        private val fmt = DecimalFormat("0.0", DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")))

        /** "+3,5" / "−6,0" (vi-VN decimal comma, real minus sign). */
        fun signed(v: Float): String {
            val r = Math.round(v * 2f) / 2f
            val s = fmt.format(kotlin.math.abs(r))
            return when { r > 0f -> "+$s"; r < 0f -> "−$s"; else -> s }
        }
    }
}
