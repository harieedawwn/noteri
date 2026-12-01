package vn.noteri.feature.intro

import androidx.compose.animation.core.CubicBezierEasing
import vn.noteri.core.design.Motion

/**
 * Intro timeline in ms (docs/spec/brand-and-sound.md). Pure functions of time so tests can sample any frame.
 * The brand intro owns its own beat durations; the exit reveal reuses Motion.LONG_MS.
 */
object IntroTimeline {
    const val DISK_END = 400
    const val BAG_END = 560
    const val PAPER_START = 300
    const val PAPER_END = 820
    const val WORD_START = 980
    const val WORD_END = 1400
    const val LINE_START = 1150
    const val TOTAL_MS = 1570
    /** Reveal into Home runs after the beats, on top of the app. */
    const val REVEAL_MS = Motion.LONG_MS
    /** Reduced motion: the final frame is held this long, then it crossfades. */
    const val HOLD_REDUCED_MS = 300

    private val spring = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1f)
    private val settle = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    private fun p(t: Int, from: Int, to: Int) = ((t - from).toFloat() / (to - from)).coerceIn(0f, 1f)

    /** 0.86 -> 1 */
    fun diskScale(t: Int) = 0.86f + 0.14f * settle.transform(p(t, 0, DISK_END))
    fun diskAlpha(t: Int) = p(t, 0, DISK_END)
    /** Bag drop in 512-space units, from 98 to 0 (about 46dp on a 240dp logo). */
    fun bagDrop(t: Int) = 98f * (1f - spring.transform(p(t, 0, BAG_END)))
    fun bagScale(t: Int) = 0.86f + 0.14f * spring.transform(p(t, 0, BAG_END))
    fun bagAlpha(t: Int) = p(t, 0, 200)
    /** Paper rise in 512 units: 96 from inside the bag, slight overshoot, settles. */
    fun paperRise(t: Int) = 96f * spring.transform(p(t, PAPER_START, PAPER_END))
    fun paperAlpha(t: Int) = if (t < PAPER_START) 0f else 1f
    fun wordAlpha(t: Int) = settle.transform(p(t, WORD_START, WORD_END))
    /** 1 -> 0 over 10 "dp" worth of lift, as a fraction of the wordmark's height. */
    fun wordLift(t: Int) = 1f - settle.transform(p(t, WORD_START, WORD_END))
    fun lineGrow(t: Int) = settle.transform(p(t, LINE_START, TOTAL_MS))
}
