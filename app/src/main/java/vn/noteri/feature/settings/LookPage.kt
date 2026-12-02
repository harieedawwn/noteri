package vn.noteri.feature.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.ThemeRepository

/** "Giao diện": mode, 12 palettes + pure hue, and (under "Thêm") effects and library layout. The header above shows the live result. */
@Composable
fun LookPage(m: SettingsModel, a: SettingsActions, expandMore: Boolean) {
    val p = m.prefs
    val tone = ThemeRepository.tone(p, isSystemInDarkTheme())
    ChoiceCard(stringResource(R.string.settings_theme), id = SettingsId.THEME) {
        Segmented(listOf(
            AppMode.Light to stringResource(R.string.theme_light), AppMode.Dim to stringResource(R.string.theme_dim),
            AppMode.Dark to stringResource(R.string.theme_dark), AppMode.System to stringResource(R.string.mode_system),
        ), p.mode, a.setMode)
    }
    ChoiceCard(stringResource(R.string.settings_palette), id = SettingsId.PALETTE) { PalettePicker(tone, p, a.setPalette, a.setHue) }
    var open by rememberSaveable { mutableStateOf(false) }
    MoreSection(open || expandMore, { open = !open }) {
        SettingsGroup { ToggleRow(stringResource(R.string.settings_reduce_effects), p.reduceEffects, a.setReduce, last = true,
            description = stringResource(R.string.settings_reduce_desc), id = SettingsId.REDUCE) }
        ChoiceCard(stringResource(R.string.settings_sort), id = SettingsId.SORT) {
            Segmented(listOf(
                SortMode.RECENT_EDIT to stringResource(R.string.sort_recent_edit),
                SortMode.RECENT_CREATE to stringResource(R.string.sort_created),
                SortMode.NAME to stringResource(R.string.sort_name),
            ), m.sort, a.setSort)
        }
        ChoiceCard(stringResource(R.string.settings_columns), id = SettingsId.COLUMNS) { Segmented(listOf(2 to "2", 3 to "3"), m.columns, a.setColumns) }
        SettingsGroup { ToggleRow(stringResource(R.string.settings_show_recent), p.showRecent, a.setShowRecent, last = true, id = SettingsId.RECENT) }
    }
}
