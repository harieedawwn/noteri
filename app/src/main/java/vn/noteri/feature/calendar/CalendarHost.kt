package vn.noteri.feature.calendar

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.noteri.AppContainer

/** Wires [CalendarViewModel] (kept per nav entry) to [CalendarScreen]. */
@Composable
fun CalendarHost(container: AppContainer, onSettings: () -> Unit) {
    val vm: CalendarViewModel = viewModel(factory = CalendarViewModel.factory(container))
    CalendarScreen(vm, onSettings)
}
