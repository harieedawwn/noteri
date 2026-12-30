package vn.noteri.feature.settings

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.feature.update.UpdateController

/** "Lịch và nhắc việc": calendar link, default reminder, week start. */
@Composable
fun TodayPage(m: SettingsModel, a: SettingsActions) {
    if (!m.calendarLinked) SettingsGroup {
        SettingsRow(NoteriIcons.Calendar, stringResource(R.string.settings_google_calendar), onClick = a.onPermissions, last = true,
            value = stringResource(R.string.sum_cal_unlinked), id = SettingsId.GCAL)
    } else ChoiceCard(stringResource(R.string.cal_accounts_title), description = stringResource(R.string.cal_accounts_hint), id = SettingsId.GCAL) {
        if (m.calendars.isEmpty()) Text(stringResource(R.string.cal_accounts_none), style = NoteriTheme.type.body, color = NoteriTheme.colors.ink2)
        else vn.noteri.feature.calendar.CalendarAccounts(m.calendars, m.hiddenCalendars, m.targetCalendar, a.setCalendarShown, a.setCalendarTarget)
    }
    ChoiceCard(stringResource(R.string.settings_default_reminder), id = SettingsId.REMIND) {
        Segmented(listOf(0, 5, 10, 30).map { min ->
            min to (if (min == 0) stringResource(R.string.settings_reminder_at_time) else stringResource(R.string.settings_reminder_value, min))
        }, m.prefs.defaultReminderMin, a.setReminder)
    }
    SettingsGroup {
        ToggleRow(stringResource(R.string.smart_remind), m.prefs.smartReminders, a.setSmartReminders, last = false, description = stringResource(R.string.smart_remind_desc), id = SettingsId.SMART_REMIND)
        ToggleRow(stringResource(R.string.settings_week_start), m.prefs.weekStartsMonday, a.setWeekMonday, last = true, id = SettingsId.WEEK)
    }
}

/** "Âm thanh": the two sound switches (the first is also on the bento tile). */
@Composable
fun SoundPage(m: SettingsModel, a: SettingsActions) {
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_ui_sounds), m.prefs.uiSounds, a.setUiSounds, last = false, id = SettingsId.UI_SOUNDS)
        ToggleRow(stringResource(R.string.settings_mute_silent), m.prefs.muteInSilent, a.setMuteInSilent, last = true, id = SettingsId.MUTE)
    }
    SettingsGroup { ToggleRow(stringResource(R.string.settings_haptics), m.prefs.haptics, a.setHaptics, last = true, description = stringResource(R.string.settings_haptics_desc), id = SettingsId.HAPTICS) }
}

@Composable
fun WidgetPage(m: SettingsModel) {
    SettingsGroup {
        SettingsRow(NoteriIcons.Grid4, stringResource(R.string.settings_widget_style), chevron = false, last = true, id = SettingsId.WIDGET,
            value = if (m.widgets == 0) stringResource(R.string.settings_widget_none_short) else stringResource(R.string.settings_widget_count, m.widgets))
    }
    Text(stringResource(R.string.settings_widget_help), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2,
        modifier = Modifier.padding(top = Space.m, start = Space.s, end = Space.s))
}

/** "Ứng dụng": update check, permissions, version, error report. */
@Composable
fun AppPage(m: SettingsModel, a: SettingsActions, container: vn.noteri.AppContainer?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val upToDate = stringResource(R.string.update_none)
    val failed = stringResource(R.string.update_failed)
    val reported = stringResource(R.string.settings_report_done)
    val checking by (container?.updates?.checking ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) }).collectAsState()
    SettingsGroup {
        SettingsRow(NoteriIcons.Check, stringResource(R.string.settings_check_update), id = SettingsId.UPDATE,
            value = if (checking) stringResource(R.string.update_checking) else null,
            onClick = {
                if (!checking && container != null) scope.launch {
                    when (container.updates.check(manual = true)) {
                        UpdateController.CheckResult.UpToDate -> Toast.makeText(ctx, upToDate, Toast.LENGTH_SHORT).show()
                        UpdateController.CheckResult.Failed -> Toast.makeText(ctx, failed, Toast.LENGTH_LONG).show()
                        UpdateController.CheckResult.Available -> Unit
                    }
                }
            })
        SettingsRow(NoteriIcons.Bell, stringResource(R.string.settings_permissions), onClick = a.onPermissions, id = SettingsId.PERMISSIONS)
        SettingsRow(NoteriIcons.Gear, stringResource(R.string.settings_version), value = m.version, chevron = false, id = SettingsId.VERSION)
        SettingsRow(NoteriIcons.Copy, stringResource(R.string.settings_report), last = true, id = SettingsId.REPORT, onClick = {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Noteri", Diagnostics.text(ctx, m.version, m.prefs)))
            Toast.makeText(ctx, reported, Toast.LENGTH_SHORT).show()
        })
    }
}
