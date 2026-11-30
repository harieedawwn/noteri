package vn.noteri.feature.today

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.noteri.AppContainer

/** Wires [TodayViewModel] (shared per nav entry) to the stateless-ish [TodayScreen]. */
@Composable
fun TodayHost(container: AppContainer, onSettings: () -> Unit) {
    val vm: TodayViewModel = viewModel(factory = TodayViewModel.factory(container))
    TodayScreen(vm, onSettings)
}
