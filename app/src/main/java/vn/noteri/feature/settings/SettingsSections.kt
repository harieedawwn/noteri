package vn.noteri.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.StatusColors
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick
import vn.noteri.feature.calibrate.penStatusText

/** Plain callbacks so the pages stay stateless (and screenshot-testable). */
class SettingsActions(
    val setTheme: (ThemeMode) -> Unit, val setReduce: (Boolean) -> Unit, val setAccent: (Int, Int) -> Unit,
    val setSort: (SortMode) -> Unit, val setColumns: (Int) -> Unit, val setShowRecent: (Boolean) -> Unit,
    val setPalm: (Boolean) -> Unit, val setFinger: (Boolean) -> Unit, val setSmoothing: (Float) -> Unit,
    val setKeepOn: (Boolean) -> Unit, val setNoteTyping: (Boolean) -> Unit,
    val setWeekMonday: (Boolean) -> Unit, val setReminder: (Int) -> Unit,
    val setUiSounds: (Boolean) -> Unit, val setMuteInSilent: (Boolean) -> Unit = {}, val setSnap: (Int) -> Unit = {},
)

/** "Viết và vẽ": smoothing preview, pen calibration card with status, palm, finger, keep awake, snap, note typing. */
@Composable
fun WritePage(ink: InkSettings, prefs: AppPrefs, a: SettingsActions, onCalibrate: () -> Unit) {
    val c = NoteriTheme.colors
    val level = when { ink.smoothing < 0.34f -> R.string.smooth_sharp; ink.smoothing < 0.67f -> R.string.smooth_medium; else -> R.string.smooth_smooth }
    ChoiceCard(stringResource(R.string.settings_smoothing), value = stringResource(level)) {
        Column {
            SmoothingCanvas(ink.smoothing)
            Slider(ink.smoothing, a.setSmoothing, valueRange = 0f..1f, modifier = Modifier.padding(top = Space.xs),
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.smooth_hint_left), style = NoteriTheme.type.caption, color = c.ink2)
                Text(stringResource(R.string.smooth_hint_right), style = NoteriTheme.type.caption, color = c.ink2)
            }
        }
    }
    CalibrateCard(ink, onCalibrate)
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_palm), ink.palmRejection, a.setPalm, last = false, description = stringResource(R.string.settings_palm_desc))
        ToggleRow(stringResource(R.string.settings_finger), ink.drawWithFinger, a.setFinger, last = false)
        ToggleRow(stringResource(R.string.settings_keep_on), prefs.keepScreenOn, a.setKeepOn, last = false)
        ToggleRow(stringResource(R.string.settings_note_typing), prefs.noteTypingFirst, a.setNoteTyping, last = true)
    }
    ChoiceCard(stringResource(R.string.snap_label), description = stringResource(R.string.settings_snap_desc)) {
        Segmented(listOf(0 to stringResource(R.string.snap_off), 1 to stringResource(R.string.snap_medium), 2 to stringResource(R.string.snap_strong)),
            ink.snap, a.setSnap)
    }
}

@Composable
private fun CalibrateCard(ink: InkSettings, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val on = !ink.stylusOffset.isIdentity || !ink.fingerOffset.isIdentity
    val chip = StatusColors.on
    Row(
        Modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(c.surface).soundClick(UiSound.Tap).clickable(onClick = onClick)
            .padding(Space.l),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Box(Modifier.size(Sizes.touchMin).background(c.surface2, Shapes.field), contentAlignment = Alignment.Center) {
            Icon(NoteriIcons.Crosshair, null, tint = c.accent, modifier = Modifier.size(Sizes.icon))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_calibrate), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            Text(penStatusText(ink.stylusOffset, ink.fingerOffset), style = NoteriTheme.type.label, color = c.ink2)
        }
        Text(stringResource(if (on) R.string.cal_chip_on else R.string.cal_chip_off), style = NoteriTheme.type.caption.copy(fontWeight = FontWeight.Bold),
            color = if (on) chip.fg else c.ink2,
            modifier = Modifier.background(if (on) chip.bg else c.surface2, Shapes.capsule).padding(horizontal = Space.m, vertical = Space.xs))
    }
}

/** "Giao diện": theme, accent, UI sounds, reduce effects. */
@Composable
fun AppearancePage(prefs: AppPrefs, a: SettingsActions) {
    ChoiceCard(stringResource(R.string.settings_theme)) {
        Segmented(listOf(
            ThemeMode.Light to stringResource(R.string.theme_light),
            ThemeMode.Dark to stringResource(R.string.theme_dark),
            ThemeMode.System to stringResource(R.string.theme_system),
        ), prefs.theme, a.setTheme)
    }
    ChoiceCard(stringResource(R.string.settings_accent)) { AccentPicker(prefs, a.setAccent) }
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_ui_sounds), prefs.uiSounds, a.setUiSounds, last = false)
        ToggleRow(stringResource(R.string.settings_mute_silent), prefs.muteInSilent, a.setMuteInSilent, last = false)
        ToggleRow(stringResource(R.string.settings_reduce_effects), prefs.reduceEffects, a.setReduce, last = true,
            description = stringResource(R.string.settings_reduce_desc))
    }
}

@Composable
fun LibraryPage(sort: SortMode, columns: Int, prefs: AppPrefs, a: SettingsActions) {
    ChoiceCard(stringResource(R.string.settings_sort)) {
        Segmented(listOf(
            SortMode.RECENT_EDIT to stringResource(R.string.sort_recent_edit),
            SortMode.RECENT_CREATE to stringResource(R.string.sort_created),
            SortMode.NAME to stringResource(R.string.sort_name),
        ), sort, a.setSort)
    }
    ChoiceCard(stringResource(R.string.settings_columns)) { Segmented(listOf(2 to "2", 3 to "3"), columns, a.setColumns) }
    SettingsGroup { ToggleRow(stringResource(R.string.settings_show_recent), prefs.showRecent, a.setShowRecent, last = true) }
}

@Composable
fun TodayPage(prefs: AppPrefs, a: SettingsActions, onCalendar: () -> Unit) {
    SettingsGroup {
        SettingsRow(NoteriIcons.Calendar, stringResource(R.string.settings_google_calendar), onClick = onCalendar, last = true)
    }
    ChoiceCard(stringResource(R.string.settings_default_reminder)) {
        Segmented(listOf(0, 5, 10, 30).map { m ->
            m to (if (m == 0) stringResource(R.string.settings_reminder_at_time) else stringResource(R.string.settings_reminder_value, m))
        }, prefs.defaultReminderMin, a.setReminder)
    }
    SettingsGroup { ToggleRow(stringResource(R.string.settings_week_start), prefs.weekStartsMonday, a.setWeekMonday, last = true) }
}

@Composable
fun WidgetPage(count: Int) {
    SettingsGroup {
        SettingsRow(NoteriIcons.Grid4, stringResource(R.string.settings_widget_style), chevron = false, last = true,
            value = if (count == 0) stringResource(R.string.settings_widget_none_short) else stringResource(R.string.settings_widget_count, count))
    }
    Text(stringResource(R.string.settings_widget_help), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2,
        modifier = Modifier.padding(top = Space.m, start = Space.s, end = Space.s))
}
