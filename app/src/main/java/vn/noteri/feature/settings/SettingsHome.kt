package vn.noteri.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.feature.library.shortDate
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.SettingsBento
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick
import vn.noteri.feature.editor.input.GestureMap

/** "Bàn điều khiển sống": a 2-column bento of live tiles, ordered by use. Tapping a tile opens its page. */
@Composable
fun SettingsHome(m: SettingsModel, a: SettingsActions, open: (SettingsPage) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Tile(SettingsPage.Look, m, Modifier.weight(1f).fillMaxHeight(), open, tall = true, sub = lookSub(m.prefs)) { LookSegments(m.prefs, a.setMode) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Tile(SettingsPage.Write, m, Modifier.fillMaxWidth(), open, sub = writeSub(m))
                Tile(SettingsPage.Gestures, m, Modifier.fillMaxWidth(), open, sub = gestureSub(m))
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Tile(SettingsPage.Library, m, Modifier.weight(1f).fillMaxHeight(), open, sub = stringResource(if (m.list) R.string.settings_view_list else R.string.settings_view_grid))
            Tile(SettingsPage.Today, m, Modifier.weight(1f).fillMaxHeight(), open, sub = todaySub(m))
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Tile(SettingsPage.Sound, m, Modifier.weight(1f).fillMaxHeight(), open, sub = stringResource(if (m.prefs.uiSounds) R.string.sum_sound_on else R.string.sum_sound_off)) {
                Switch(m.prefs.uiSounds, a.setUiSounds, colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = NoteriTheme.colors.onAccent, checkedTrackColor = NoteriTheme.colors.accent,
                    uncheckedThumbColor = NoteriTheme.colors.surface, uncheckedTrackColor = NoteriTheme.colors.surface2, uncheckedBorderColor = NoteriTheme.colors.line))
            }
            Tile(SettingsPage.Widget, m, Modifier.weight(1f).fillMaxHeight(), open,
                sub = if (m.widgets == 0) stringResource(R.string.settings_widget_none_short) else stringResource(R.string.sum_widgets_set, m.widgets))
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Tile(SettingsPage.Backup, m, Modifier.weight(1f).fillMaxHeight(), open, sub = when (m.prefs.autoBackupResult) {
                "ok" -> stringResource(R.string.sum_backup_auto_ok, shortDate(java.time.Instant.ofEpochMilli(m.prefs.autoBackupLast).atZone(java.time.ZoneId.systemDefault()).toLocalDate()))
                "fail" -> stringResource(R.string.sum_backup_auto_fail)
                else -> stringResource(R.string.sum_backup_short)
            })
            Tile(SettingsPage.App, m, Modifier.weight(1f).fillMaxHeight(), open,
                sub = stringResource(if (m.updateAvailable) R.string.sum_app_new else R.string.sum_app_latest, m.version))
        }
    }
}

/** One tile: live preview on top (tall tiles show [extra] under it), title and a one-line status below. */
@Composable
private fun Tile(
    page: SettingsPage, m: SettingsModel, modifier: Modifier, open: (SettingsPage) -> Unit, sub: String, tall: Boolean = false,
    extra: (@Composable () -> Unit)? = null,
) {
    val c = NoteriTheme.colors
    Column(
        modifier.settingsBounds(page).clip(Shapes.card).background(c.surface).soundClick(UiSound.Tap).clickable { open(page) }
            .heightIn(min = SettingsBento.tileMinHeight).padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f, fill = tall), Alignment.TopStart) {
            SettingsPreview(page, m, height = if (tall) SettingsBento.tallPreviewHeight else SettingsBento.tilePreviewHeight)
        }
        if (extra != null) Box(Modifier.fillMaxWidth(), Alignment.CenterStart) { extra() }
        Column {
            Text(stringResource(page.title), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(sub, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Compact Sáng / Dịu / Tối switch drawn right on the Giao diện tile; the app theme (and this tile) change instantly. */
@Composable
private fun LookSegments(p: AppPrefs, set: (AppMode) -> Unit) {
    val c = NoteriTheme.colors
    val opts = listOf(AppMode.Light to R.string.theme_light, AppMode.Dim to R.string.theme_dim, AppMode.Dark to R.string.theme_dark)
    Row(Modifier.fillMaxWidth().height(SettingsBento.miniSegHeight).clip(Shapes.capsule).background(c.surface2).padding(Space.xs)) {
        opts.forEach { (mode, label) ->
            val on = mode == p.mode
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(Shapes.capsule).background(if (on) c.surface else c.surface2)
                    .soundClick(UiSound.Tool).clickable { set(mode) },
                Alignment.Center,
            ) { Text(stringResource(label), style = NoteriTheme.type.tab, color = if (on) c.ink else c.ink2, maxLines = 1) }
        }
    }
}

@Composable
private fun lookSub(p: AppPrefs): String = stringResource(when (p.mode) {
    AppMode.Light -> R.string.theme_light; AppMode.Dim -> R.string.theme_dim; AppMode.Dark -> R.string.theme_dark; AppMode.System -> R.string.mode_system
})

@Composable
private fun writeSub(m: SettingsModel): String {
    val on = !m.ink.stylusOffset.isIdentity || !m.ink.fingerOffset.isIdentity
    return stringResource(if (on) R.string.sum_offset_on else R.string.sum_offset_off)
}

@Composable
private fun gestureSub(m: SettingsModel): String {
    val a = GestureMap.parse(m.ink.gestureMap).action(2, false)
    return stringResource(R.string.sum_gesture_two, stringResource(a.label))
}

@Composable
private fun todaySub(m: SettingsModel): String {
    val link = stringResource(if (m.calendarLinked) R.string.sum_cal_linked else R.string.sum_cal_unlinked)
    val min = m.prefs.defaultReminderMin
    val remind = if (min == 0) stringResource(R.string.sum_today_at) else stringResource(R.string.sum_today_before, min)
    return "$link, ${remind.replaceFirstChar { it.lowercase() }}"
}
