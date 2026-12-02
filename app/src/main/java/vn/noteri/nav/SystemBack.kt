package vn.noteri.nav

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavDestination.Companion.hasRoute
import vn.noteri.core.sound.UiSound

/**
 * Top-bar back arrows dispatch the system back, so the arrow and the back gesture run the exact same path
 * (NavHost's predictive pop, same transition, same sound) instead of a separate `popBackStack()`.
 */
@Composable
fun rememberSystemBack(): () -> Unit {
    val owner = LocalOnBackPressedDispatcherOwner.current
    return remember(owner) { { owner?.onBackPressedDispatcher?.onBackPressed() } }
}

/** Plays ui_close when a page or folder leaves the back stack: at commit, never at predictive-back start. */
@Composable
internal fun CloseSoundOnPop(nav: NavHostController) {
    LaunchedEffect(nav) {
        var prev: List<NavBackStackEntry> = emptyList()
        nav.currentBackStack.collect { list ->
            val top = prev.lastOrNull()
            if (top != null && isPage(top) && list.none { it.id == top.id }) UiSound.Close.play()
            prev = list
        }
    }
}

/** Editor and folder screens are the ones with an open/close sound pair. */
internal fun isPage(e: NavBackStackEntry): Boolean =
    e.destination.hasRoute<Route.Editor>() || e.destination.hasRoute<Route.FolderView>()
