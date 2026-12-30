package vn.noteri.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import vn.noteri.core.design.Motion

/** Push/pop transforms only (offset + alpha); crossfade when reduced motion is on. */
internal object Transitions {
    private const val SHIFT_DIV = 4

    fun enter(reduced: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduced) fadeIn(Motion.standard(Motion.SHORT_MS))
        else slideInHorizontally(Motion.emphasized(Motion.LONG_MS)) { it / SHIFT_DIV } + fadeIn(Motion.standard(Motion.SHORT_MS))
    }
    fun exit(reduced: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduced) fadeOut(Motion.standard(Motion.SHORT_MS))
        else slideOutHorizontally(Motion.emphasized(Motion.LONG_MS)) { -it / SHIFT_DIV } + fadeOut(Motion.standard(Motion.SHORT_MS))
    }
    fun popEnter(reduced: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduced) fadeIn(Motion.standard(Motion.SHORT_MS))
        else slideInHorizontally(Motion.emphasized(Motion.LONG_MS)) { -it / SHIFT_DIV } + fadeIn(Motion.standard(Motion.SHORT_MS))
    }
    /** While the finger drags back: the same fade and short slide as the arrow, following the finger. Never the library's shrink to 70 %. */
    fun backEnter(reduced: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> EnterTransition = { popEnter(reduced)() }
    fun backExit(reduced: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> ExitTransition = {
        if (reduced) fadeOut(Motion.standard(Motion.SHORT_MS))
        else slideOutHorizontally(Motion.standard(Motion.LONG_MS)) { it / SHIFT_DIV } + fadeOut(Motion.standard(Motion.LONG_MS))
    }
    fun popExit(reduced: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduced) fadeOut(Motion.standard(Motion.SHORT_MS))
        else slideOutHorizontally(Motion.emphasized(Motion.LONG_MS)) { it / SHIFT_DIV } + fadeOut(Motion.standard(Motion.SHORT_MS))
    }
}
