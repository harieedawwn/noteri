package vn.noteri.nav

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController

/**
 * Opens [route] from a user tap; false when ignored. Ignored while the screen on top is still moving (a second tap during the open
 * transition), and `launchSingleTop` makes a duplicate of the same route replace instead of stack, so one tap = one
 * editor and one back press always lands on the screen the user came from.
 */
fun NavController.openOnce(route: Route): Boolean {
    val top = currentBackStackEntry
    if (top != null && top.lifecycle.currentState != Lifecycle.State.RESUMED) return false
    navigate(route) { launchSingleTop = true }
    return true
}

/** Deep links (widgets, search results) skip the "settled" check, they are not user double taps. */
fun NavController.openSingleTop(route: Route) = navigate(route) { launchSingleTop = true }

/**
 * Leaves [entry] by popping exactly that route, the same pop (and transition) the system back gesture runs, but not
 * routed through the activity's dispatcher where another BackHandler (an update dialog, a half-finished predictive
 * back) could swallow it. Ignored when [entry] is no longer the top (already leaving).
 */
fun NavController.popOwn(entry: NavBackStackEntry): Boolean =
    if (currentBackStackEntry?.id == entry.id) popBackStack() else false

/** The notes still open under [route], itself last. */
fun linkTrail(route: Route.Editor): List<String> = route.from.split(',').filter { it.isNotEmpty() } + route.docId

/**
 * A link in [from] was tapped: back returns to it. A note that is already open further down is returned to instead of
 * being opened twice (two editors on one note would overwrite each other).
 */
fun NavController.openLinked(from: Route.Editor, docId: String) {
    val top = currentBackStackEntry
    if (top != null && top.lifecycle.currentState != Lifecycle.State.RESUMED) return
    val trail = linkTrail(from)
    val at = trail.indexOf(docId)
    if (at >= 0) repeat(trail.lastIndex - at) { popBackStack() } else navigate(Route.Editor(docId, from = trail.joinToString(",")))
}
