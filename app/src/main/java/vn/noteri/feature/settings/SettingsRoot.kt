package vn.noteri.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.SettingsTiles
import vn.noteri.core.design.AccentPalette

/** Root: theme picker, then three groups of navigation rows with a live one-line summary of the current values. */
@Composable
fun SettingsRoot(
    prefs: AppPrefs, ink: InkSettings, sort: SortMode, columns: Int, widgets: Int, a: SettingsActions, open: (SettingsPage) -> Unit,
) {
    ThemePicker(prefs.theme, a.setTheme, mapOf(
        ThemeMode.Light to stringResource(R.string.theme_light), ThemeMode.Dark to stringResource(R.string.theme_dark),
        ThemeMode.System to stringResource(R.string.theme_system),
    ))
    SettingsGroup {
        NavRow(NoteriIcons.Pen, SettingsTiles.write, stringResource(R.string.settings_write), writeSummary(ink), false) { open(SettingsPage.Write) }
        NavRow(NoteriIcons.Moon, SettingsTiles.look, stringResource(R.string.settings_appearance), lookSummary(prefs), false) { open(SettingsPage.Look) }
        NavRow(NoteriIcons.Library, SettingsTiles.library, stringResource(R.string.settings_library), librarySummary(sort, columns), true) { open(SettingsPage.Library) }
    }
    SettingsGroup {
        val today = if (prefs.defaultReminderMin == 0) stringResource(R.string.sum_today_at)
            else stringResource(R.string.sum_today_before, prefs.defaultReminderMin)
        NavRow(NoteriIcons.Calendar, SettingsTiles.today, stringResource(R.string.settings_today), today, false) { open(SettingsPage.Today) }
        NavRow(NoteriIcons.Grid4, SettingsTiles.widget, stringResource(R.string.settings_widget),
            if (widgets == 0) stringResource(R.string.settings_widget_none_short) else stringResource(R.string.sum_widget_count, widgets), true) { open(SettingsPage.Widget) }
    }
    SettingsGroup {
        NavRow(NoteriIcons.Download, SettingsTiles.backup, stringResource(R.string.settings_backup), stringResource(R.string.sum_backup), false) { open(SettingsPage.Backup) }
        NavRow(NoteriIcons.Info, SettingsTiles.app, stringResource(R.string.settings_app), stringResource(R.string.sum_app), true) { open(SettingsPage.App) }
    }
}

@Composable
private fun writeSummary(ink: InkSettings): String {
    val parts = buildList {
        if (ink.palmRejection) add(stringResource(R.string.sum_write_palm))
        if (!ink.stylusOffset.isIdentity || !ink.fingerOffset.isIdentity) add(stringResource(R.string.sum_write_offset))
    }
    return if (parts.isEmpty()) stringResource(R.string.sum_default) else parts.joinToString(", ").replaceFirstChar { it.uppercase() }
}

@Composable
private fun lookSummary(prefs: AppPrefs): String {
    val accent = when (prefs.accentIndex) {
        0 -> stringResource(R.string.sum_accent_default)
        AccentPalette.CUSTOM_INDEX -> stringResource(R.string.sum_accent_custom)
        else -> stringResource(R.string.sum_accent_n, prefs.accentIndex)
    }
    return stringResource(R.string.sum_look, accent, stringResource(if (prefs.uiSounds) R.string.sum_sound_on else R.string.sum_sound_off))
}

@Composable
private fun librarySummary(sort: SortMode, columns: Int): String {
    val s = when (sort) {
        SortMode.RECENT_EDIT -> R.string.sort_recent_edit; SortMode.RECENT_CREATE -> R.string.sort_created; SortMode.NAME -> R.string.sort_name; SortMode.MANUAL -> R.string.sort_manual
    }
    return stringResource(R.string.sum_library, stringResource(s), columns)
}
