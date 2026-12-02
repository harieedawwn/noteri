package vn.noteri.feature.intro

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import vn.noteri.core.design.Motion

/**
 * Intro v3 timeline in ms (docs/spec/v3/motion.md). Pure functions of time so tests can sample any frame.
 * Frame 0 equals the system splash (blue + static icon), so the handoff has no jump.
 */
object IntroTimeline {
    const val HOLD_END = 120
    const val HOP_PEAK = 360
    const val HOP_LAND = 520
    const val HOP_END = 640
    const val PAPER_START = 260
    const val PAPER_END = 820
    const val WORD_START = 520
    const val WORD_END = 900
    const val LINE_START = 700
    const val LINE_END = 1060
    const val CONTRACT_START = 1050
    const val CONTRACT_END = 1570
    const val FADE_START = 1380
    const val TOTAL_MS = 1680
    /** Reduced motion: frame 0 cross-fades out over this long. */
    const val REDUCED_FADE_MS = 250

    /** Bag hop height in dp (upwards). */
    const val HOP_DP = 26f
    /** Paper travel in 512-logo units: how far it sits down inside the bag before it slides out. */
    const val PAPER_SINK = 96f
    /** Final tile scale when the intro hands over. */
    const val END_SCALE = 0.86f

    private val out: Easing = Motion.standard
    private val inEase: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    private val springy = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)

    fun p(t: Float, from: Int, to: Int) = ((t - from) / (to - from)).coerceIn(0f, 1f)
    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    /** Bag lift in dp: 0 → 26 up (ease out) → 0 (ease in), landing at [HOP_LAND]. */
    fun bagLift(t: Float): Float = when {
        t < HOLD_END -> 0f
        t < HOP_PEAK -> HOP_DP * out.transform(p(t, HOLD_END, HOP_PEAK))
        else -> HOP_DP * (1f - inEase.transform(p(t, HOP_PEAK, HOP_LAND)))
    }

    /** Squash/stretch: stretch 0.92/1.06 on take-off, squash 1.05/0.95 on landing, then 1/1. */
    fun bagSx(t: Float): Float = squash(t, 0.92f, 1.05f)
    fun bagSy(t: Float): Float = squash(t, 1.06f, 0.95f)
    private fun squash(t: Float, stretch: Float, land: Float): Float = when {
        t < HOLD_END -> 1f
        t < HOLD_END + 120 -> lerp(1f, stretch, out.transform(p(t, HOLD_END, HOLD_END + 120)))
        t < HOP_PEAK -> lerp(stretch, 1f, out.transform(p(t, HOLD_END + 120, HOP_PEAK)))
        t < HOP_LAND -> 1f
        t < HOP_LAND + 40 -> lerp(1f, land, p(t, HOP_LAND, HOP_LAND + 40))
        else -> lerp(land, 1f, springy.transform(p(t, HOP_LAND + 40, HOP_END)))
    }

    /** Paper sink in logo units: tucks into the bag on take-off, then slides up out of it (slight overshoot). */
    fun paperSink(t: Float): Float = when {
        t < HOLD_END -> 0f
        t < PAPER_START -> PAPER_SINK * out.transform(p(t, HOLD_END, PAPER_START))
        else -> PAPER_SINK * (1f - springy.transform(p(t, PAPER_START, PAPER_END)))
    }

    fun wordAlpha(t: Float) = out.transform(p(t, WORD_START, WORD_END))
    /** 1 → 0: fraction of the wordmark lift still to travel. */
    fun wordLift(t: Float) = 1f - out.transform(p(t, WORD_START, WORD_END))
    fun lineGrow(t: Float) = out.transform(p(t, LINE_START, LINE_END))

    /** 0 = blue fills the screen, 1 = blue is the icon tile. */
    fun contract(t: Float) = Motion.emphasized.transform(p(t, CONTRACT_START, CONTRACT_END))
    /** Library behind: 0 hidden → 1 shown (scale 0.96 → 1). */
    fun reveal(t: Float) = contract(t)
    fun tileAlpha(t: Float) = 1f - out.transform(p(t, FADE_START, TOTAL_MS))
    fun tileScale(t: Float) = lerp(1f, END_SCALE, out.transform(p(t, FADE_START, TOTAL_MS)))

    /** Where a tap jumps to: straight into the hand-over. */
    fun skipTarget(t: Float) = maxOf(t, CONTRACT_START.toFloat())
}
