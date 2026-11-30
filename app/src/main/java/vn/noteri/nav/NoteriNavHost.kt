package vn.noteri.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.onboarding.PermissionsScreen
import vn.noteri.feature.settings.SettingsScreen
import vn.noteri.nav.home.HomeScreen

@Composable
fun NoteriNavHost(onboardingDone: Boolean = true) {
    val nav = rememberNavController()
    val r = NoteriTheme.reducedMotion
    NavHost(
        navController = nav,
        startDestination = if (onboardingDone) Route.Home else Route.Onboarding,
        enterTransition = Transitions.enter(r),
        exitTransition = Transitions.exit(r),
        popEnterTransition = Transitions.popEnter(r),
        popExitTransition = Transitions.popExit(r),
    ) {
        composable<Route.Home> {
            HomeScreen(onSettings = { nav.navigate(Route.Settings) }, onSearch = { nav.navigate(Route.Search) })
        }
        composable<Route.Settings> { SettingsScreen(onBack = { nav.popBackStack() }, onPermissions = { nav.navigate(Route.Permissions) }) }
        composable<Route.Permissions> { PermissionsScreen(firstRun = false, onDone = { nav.popBackStack() }) }
        composable<Route.Search> { StubScreen(vn.noteri.R.string.stub_search) { nav.popBackStack() } }
        composable<Route.Editor> { StubScreen(vn.noteri.R.string.stub_editor) { nav.popBackStack() } }
        composable<Route.Calibrate> { StubScreen(vn.noteri.R.string.stub_calibrate) { nav.popBackStack() } }
        composable<Route.Onboarding> {
            PermissionsScreen(firstRun = true, onDone = {
                nav.navigate(Route.Home) { popUpTo<Route.Onboarding> { inclusive = true } }
            })
        }
    }
}
