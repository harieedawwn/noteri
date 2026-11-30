package vn.noteri.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import vn.noteri.core.design.NoteriTheme
import vn.noteri.nav.home.HomeScreen

@Composable
fun NoteriNavHost() {
    val nav = rememberNavController()
    val r = NoteriTheme.reducedMotion
    NavHost(
        navController = nav,
        startDestination = Route.Home,
        enterTransition = Transitions.enter(r),
        exitTransition = Transitions.exit(r),
        popEnterTransition = Transitions.popEnter(r),
        popExitTransition = Transitions.popExit(r),
    ) {
        composable<Route.Home> {
            HomeScreen(onSettings = { nav.navigate(Route.Settings) }, onSearch = { nav.navigate(Route.Search) })
        }
        composable<Route.Settings> { StubScreen(vn.noteri.R.string.settings) { nav.popBackStack() } }
        composable<Route.Search> { StubScreen(vn.noteri.R.string.stub_search) { nav.popBackStack() } }
        composable<Route.Editor> { StubScreen(vn.noteri.R.string.stub_editor) { nav.popBackStack() } }
        composable<Route.Calibrate> { StubScreen(vn.noteri.R.string.stub_calibrate) { nav.popBackStack() } }
        composable<Route.Onboarding> { StubScreen(vn.noteri.R.string.stub_onboarding) { nav.popBackStack() } }
    }
}
