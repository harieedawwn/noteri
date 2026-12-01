package vn.noteri.feature.audio

import kotlin.math.pow
import kotlin.math.sqrt

/** Pure waveform maths (port of the old app's wfN/wfR/wfP) so it is unit-testable. Bars are 10..100. */
object Waveform {
    /** Normalizes raw levels (any scale, ≥ 0) to bar heights 10..100 with a gentle curve. */
    fun normalize(levels: List<Float>): List<Int> {
        val max = levels.maxOrNull()?.coerceAtLeast(1e-6f) ?: return emptyList()
        return levels.map { (10 + 90 * (it / max).toDouble().pow(0.75)).toInt().coerceIn(10, 100) }
    }

    /** Peak-reduces [src] to [n] buckets; an empty source gives flat low bars. */
    fun reduce(src: List<Float>, n: Int): List<Float> {
        if (src.isEmpty()) return List(n) { 0f }
        return List(n) { i ->
            val s = src.size * i / n
            val e = maxOf(s + 1, src.size * (i + 1) / n)
            var m = 0f
            for (j in s until minOf(e, src.size)) if (src[j] > m) m = src[j]
            m
        }
    }

    /** Waveform stored with a clip: [levels] are live amplitude samples (0..32767) taken while recording. */
    fun fromLevels(levels: List<Float>, bars: Int = AudioFiles.BARS): List<Int> =
        if (levels.isEmpty()) List(bars) { 14 } else normalize(reduce(levels, bars))

    /** Root-mean-square of [n] equal slices of 16-bit PCM-like samples (used for imports that we can decode). */
    fun rms(samples: ShortArray, n: Int = AudioFiles.BARS): List<Float> = List(n) { i ->
        val a = samples.size * i / n; val b = samples.size * (i + 1) / n
        var s = 0.0; var c = 0
        for (j in a until b) { s += samples[j].toDouble() * samples[j]; c++ }
        sqrt(s / maxOf(c, 1)).toFloat()
    }

    /** Fraction 0..1 of the clip for a tap/drag at [x] inside a bar area of [width] px. */
    fun fractionAt(x: Float, width: Float): Float = if (width <= 0f) 0f else (x / width).coerceIn(0f, 1f)

    /** mm:ss, or h:mm:ss for an hour or more. */
    fun clock(ms: Long): String {
        val s = (ms.coerceAtLeast(0) / 1000).toInt()
        val h = s / 3600; val m = s % 3600 / 60; val ss = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
    }
}
