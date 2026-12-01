package vn.noteri.feature.settings

import vn.noteri.core.sound.UiSound
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space

/** Plain callbacks so the sections stay stateless (and screenshot-testable). */
class SettingsActions(
    val setTheme: (ThemeMode) -> Unit, val setReduce: (Boolean) -> Unit, val setAccent: (Int, Int) -> Unit,
    val setSort: (SortMode) -> Unit, val setColumns: (Int) -> Unit, val setShowRecent: (Boolean) -> Unit,
    val setPalm: (Boolean) -> Unit, val setFinger: (Boolean) -> Unit, val setSmoothing: (Float) -> Unit,
    val setKeepOn: (Boolean) -> Unit, val setNoteTyping: (Boolean) -> Unit,
    val setWeekMonday: (Boolean) -> Unit, val setReminder: (Int) -> Unit,
    val setUiSounds: (Boolean) -> Unit,
)

@Composable
fun AppearanceSection(prefs: AppPrefs, a: SettingsActions) {
    SettingsRow(NoteriIcons.Gear, stringResource(R.string.settings_theme), chevron = false) {}
    Inset {
        Segmented(listOf(
            ThemeMode.System to stringResource(R.string.theme_system),
            ThemeMode.Light to stringResource(R.string.theme_light),
            ThemeMode.Dark to stringResource(R.string.theme_dark),
        ), prefs.theme, a.setTheme)
    }
    SettingsDivider()
    SettingsRow(NoteriIcons.Palette, stringResource(R.string.settings_accent), chevron = false) {}
    AccentPicker(prefs, a.setAccent)
    SettingsDivider()
    SettingsRow(NoteriIcons.Highlighter, stringResource(R.string.settings_reduce_effects), sound = UiSound.Toggle, onClick = { a.setReduce(!prefs.reduceEffects) },
        trailing = { SettingsSwitch(prefs.reduceEffects, a.setReduce) })
    SettingsDivider()
    SettingsRow(NoteriIcons.Bell, stringResource(R.string.settings_ui_sounds), sound = UiSound.Toggle, onClick = { a.setUiSounds(!prefs.uiSounds) },
        trailing = { SettingsSwitch(prefs.uiSounds, a.setUiSounds) })
}

@Composable
fun LibrarySection(sort: SortMode, columns: Int, prefs: AppPrefs, a: SettingsActions) {
    SettingsRow(NoteriIcons.Library, stringResource(R.string.settings_sort), chevron = false) {}
    Inset {
        Segmented(listOf(
            SortMode.RECENT_EDIT to stringResource(R.string.sort_recent_edit),
            SortMode.RECENT_CREATE to stringResource(R.string.sort_created),
            SortMode.NAME to stringResource(R.string.sort_name),
        ), sort, a.setSort)
    }
    SettingsDivider()
    SettingsRow(NoteriIcons.Shapes, stringResource(R.string.settings_columns), chevron = false) {}
    Inset { Segmented(listOf(2 to "2", 3 to "3"), columns, a.setColumns) }
    SettingsDivider()
    SettingsRow(NoteriIcons.Pin, stringResource(R.string.settings_show_recent), sound = UiSound.Toggle, onClick = { a.setShowRecent(!prefs.showRecent) },
        trailing = { SettingsSwitch(prefs.showRecent, a.setShowRecent) })
}

@Composable
fun WriteSection(ink: InkSettings, prefs: AppPrefs, a: SettingsActions, onCalibrate: () -> Unit) {
    val c = NoteriTheme.colors
    SettingsRow(NoteriIcons.Lasso, stringResource(R.string.settings_palm), sound = UiSound.Toggle, onClick = { a.setPalm(!ink.palmRejection) },
        trailing = { SettingsSwitch(ink.palmRejection, a.setPalm) })
    SettingsDivider()
    SettingsRow(NoteriIcons.Pen, stringResource(R.string.settings_finger), sound = UiSound.Toggle, onClick = { a.setFinger(!ink.drawWithFinger) },
        trailing = { SettingsSwitch(ink.drawWithFinger, a.setFinger) })
    SettingsDivider()
    SettingsRow(NoteriIcons.Marker, stringResource(R.string.settings_smoothing), chevron = false) {}
    Inset {
        Slider(ink.smoothing, a.setSmoothing, valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2))
    }
    SettingsDivider()
    SettingsRow(NoteriIcons.Pen, stringResource(R.string.settings_calibrate), onClick = onCalibrate)
    SettingsDivider()
    SettingsRow(NoteriIcons.Unlock, stringResource(R.string.settings_keep_on), sound = UiSound.Toggle, onClick = { a.setKeepOn(!prefs.keepScreenOn) },
        trailing = { SettingsSwitch(prefs.keepScreenOn, a.setKeepOn) })
    SettingsDivider()
    SettingsRow(NoteriIcons.Text, stringResource(R.string.settings_note_typing), sound = UiSound.Toggle, onClick = { a.setNoteTyping(!prefs.noteTypingFirst) },
        trailing = { SettingsSwitch(prefs.noteTypingFirst, a.setNoteTyping) })
}

@Composable
fun TodaySection(prefs: AppPrefs, a: SettingsActions, onCalendar: () -> Unit) {
    SettingsRow(NoteriIcons.Calendar, stringResource(R.string.settings_google_calendar), onClick = onCalendar)
    SettingsDivider()
    SettingsRow(NoteriIcons.Bell, stringResource(R.string.settings_default_reminder), chevron = false) {}
    Inset {
        Segmented(listOf(0, 5, 10, 30).map { m ->
            m to (if (m == 0) stringResource(R.string.settings_reminder_at_time) else stringResource(R.string.settings_reminder_value, m))
        }, prefs.defaultReminderMin, a.setReminder)
    }
    SettingsDivider()
    SettingsRow(NoteriIcons.Calendar, stringResource(R.string.settings_week_start), sound = UiSound.Toggle, onClick = { a.setWeekMonday(!prefs.weekStartsMonday) },
        trailing = { SettingsSwitch(prefs.weekStartsMonday, a.setWeekMonday) })
}

@Composable
private fun Inset(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = Space.l).padding(bottom = Space.m)) { content() }
}
