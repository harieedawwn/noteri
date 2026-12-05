package vn.noteri.feature.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet

/** Quick switch from the Lịch header: same list as Cài đặt, applied at once. */
@Composable
fun AccountsSheet(vm: CalendarViewModel, onClose: () -> Unit) {
    var list by remember { mutableStateOf<List<CalendarInfo>?>(null) }
    val hidden by vm.hiddenCalendars.collectAsState()
    val target by vm.target.collectAsState()
    LaunchedEffect(Unit) { list = vm.allCalendars() }
    NoteriSheet(onClose, stringResource(R.string.cal_accounts_title)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.cal_accounts_hint), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2, modifier = Modifier.padding(bottom = Space.s))
            val l = list
            if (l != null && l.isEmpty()) Text(stringResource(R.string.cal_accounts_none), style = NoteriTheme.type.body, color = NoteriTheme.colors.ink2)
            else if (l != null) CalendarAccounts(l, hidden, target, vm::setShown, vm::setTarget)
        }
    }
}
