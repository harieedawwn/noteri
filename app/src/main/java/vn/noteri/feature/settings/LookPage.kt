package vn.noteri.feature.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.settings.ThemeRepository

/** "Giao diện": mode, 12 palettes + pure hue, the desk, and (under "Thêm") effects. The header above shows the live result. */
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
    ChoiceCard(stringResource(R.string.settings_desk), id = SettingsId.DESK) { DeskPicker(tone, p, a.setDesk) }
    var open by rememberSaveable { mutableStateOf(false) }
    MoreSection(open || expandMore, { open = !open }) {
        SettingsGroup { ToggleRow(stringResource(R.string.settings_reduce_effects), p.reduceEffects, a.setReduce, last = true,
            description = stringResource(R.string.settings_reduce_desc), id = SettingsId.REDUCE) }
    }
}
