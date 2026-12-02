package vn.noteri.core.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/** Motion tokens (docs/DESIGN.md). Every animation in the app takes its curve and duration from here. */
object Motion {
    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val emphasized = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    const val PRESS_MS = 120
    const val SHORT_MS = 200
    const val MEDIUM_MS = 280
    const val LONG_MS = 420
    /** Checkbox fill (to-do check). */
    const val CHECK_MS = 160
    const val PRESS_SCALE = 0.97f
    /** Delay between items of a staggered entrance (create sheet tiles). */
    const val STAGGER_MS = 45

    fun <T> standard(ms: Int = SHORT_MS): FiniteAnimationSpec<T> = tween(ms, easing = standard)
    fun <T> emphasized(ms: Int = LONG_MS): FiniteAnimationSpec<T> = tween(ms, easing = emphasized)
    fun <T> exit(enterMs: Int = SHORT_MS): FiniteAnimationSpec<T> = tween((enterMs * 0.8f).toInt(), easing = exit)

    /** Drag, fling, settle: no overshoot on everyday UI. */
    fun <T> settle(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
}

/** True when the user turned on "Giảm chuyển động" or the system animator scale is 0. */
val LocalReducedMotion = staticCompositionLocalOf { false }
