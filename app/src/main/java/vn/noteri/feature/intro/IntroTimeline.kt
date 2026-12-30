package vn.noteri.feature.intro

import androidx.compose.animation.core.Easing
import vn.noteri.core.design.Motion

/**
 * Intro timeline in ms. The logo itself stands still (no logo animation has been chosen yet): the name comes in under it, then the
 * blue contracts into the icon tile and hands over. Pure functions of time; frame 0 equals the system splash.
 */
object IntroTimeline {
    const val WORD_START = 80
    const val WORD_END = 420
    const val CONTRACT_START = 620
    const val CONTRACT_END = 1120
    const val FADE_START = 940
    const val TOTAL_MS = 1240
    /** Reduced motion: frame 0 cross-fades out over this long. */
    const val REDUCED_FADE_MS = 250
    /** Final tile scale when the intro hands over. */
    const val END_SCALE = 0.86f

    private val out: Easing = Motion.standard

    fun p(t: Float, from: Int, to: Int) = ((t - from) / (to - from)).coerceIn(0f, 1f)
    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    fun wordAlpha(t: Float) = out.transform(p(t, WORD_START, WORD_END))
    /** 1 → 0: fraction of the wordmark lift still to travel. */
    fun wordLift(t: Float) = 1f - out.transform(p(t, WORD_START, WORD_END))
    /** 0 = blue fills the screen, 1 = blue is the icon tile. */
    fun contract(t: Float) = Motion.emphasized.transform(p(t, CONTRACT_START, CONTRACT_END))
    /** Library behind: 0 hidden → 1 shown (scale 0.96 → 1). */
    fun reveal(t: Float) = contract(t)
    fun tileAlpha(t: Float) = 1f - out.transform(p(t, FADE_START, TOTAL_MS))
    fun tileScale(t: Float) = lerp(1f, END_SCALE, out.transform(p(t, FADE_START, TOTAL_MS)))

    /** Where a tap jumps to: straight into the hand-over. */
    fun skipTarget(t: Float) = maxOf(t, CONTRACT_START.toFloat())
}
