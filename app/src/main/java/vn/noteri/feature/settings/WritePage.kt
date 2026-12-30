package vn.noteri.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import vn.noteri.R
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

/** "Viết và vẽ": smoothing slider (the stroke above is its live preview), pen offset, palm and finger; the rest under "Thêm". */
@Composable
fun WritePage(m: SettingsModel, a: SettingsActions, expandMore: Boolean) {
    val c = NoteriTheme.colors
    val ink = m.ink
    val level = when { ink.smoothing < 0.34f -> R.string.smooth_sharp; ink.smoothing < 0.67f -> R.string.smooth_medium; else -> R.string.smooth_smooth }
    ChoiceCard(stringResource(R.string.settings_smoothing), value = stringResource(level), id = SettingsId.SMOOTH) {
        Column {
            Slider(ink.smoothing, a.setSmoothing, valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.smooth_hint_left), style = NoteriTheme.type.caption, color = c.ink2)
                Text(stringResource(R.string.smooth_hint_right), style = NoteriTheme.type.caption, color = c.ink2)
            }
        }
    }
    CalibrateCard(ink, a.onCalibrate)
    ChoiceCard(stringResource(R.string.settings_dock_size), description = stringResource(R.string.settings_dock_size_desc), id = SettingsId.DOCK_SIZE) {
        Segmented(listOf(0 to stringResource(R.string.size_small), 1 to stringResource(R.string.size_normal), 2 to stringResource(R.string.size_large)), m.prefs.dockSize, a.setDockSize)
    }
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_palm), ink.palmRejection, a.setPalm, last = false, description = stringResource(R.string.settings_palm_desc), id = SettingsId.PALM)
        ToggleRow(stringResource(R.string.settings_finger), ink.drawWithFinger, a.setFinger, last = true, id = SettingsId.FINGER)
    }
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_hold_shape), ink.holdToShape, a.setHoldShape, last = false,
            description = stringResource(R.string.settings_hold_shape_desc), id = SettingsId.HOLD_SHAPE)
        ToggleRow(stringResource(R.string.settings_smooth_mode), ink.smooth, a.setSmoothMode, last = true,
            description = stringResource(R.string.settings_smooth_mode_desc), id = SettingsId.SMOOTH_MODE)
    }
    var consent by rememberSaveable { mutableStateOf(false) }
    val on = m.prefs.recognize == 1
    SettingsGroup {
        ToggleRow(stringResource(R.string.recog_setting), on, { v ->
            when {
                // "Chưa tải được gói, chạm để thử lại": the tap retries; it must not switch recognition off.
                m.recognizeState == vn.noteri.feature.recognize.RecognizeState.FAILED && on -> a.retryRecognize()
                v && m.prefs.recognize == 0 -> consent = true
                else -> a.setRecognize(v)
            }
        }, last = true,
            description = stringResource(when (m.recognizeState) {
                vn.noteri.feature.recognize.RecognizeState.DOWNLOADING -> R.string.recog_state_downloading
                vn.noteri.feature.recognize.RecognizeState.FAILED -> R.string.recog_state_failed
                else -> R.string.recog_setting_desc
            }), id = SettingsId.RECOGNIZE)
    }
    if (consent) vn.noteri.feature.recognize.RecognizeConsentSheet(onAgree = { consent = false; a.setRecognize(true) }, onLater = { consent = false })
    var open by rememberSaveable { mutableStateOf(false) }
    MoreSection(open || expandMore, { open = !open }) {
        SettingsGroup {
            ToggleRow(stringResource(R.string.settings_keep_on), m.prefs.keepScreenOn, a.setKeepOn, last = false, id = SettingsId.KEEP_ON)
            ToggleRow(stringResource(R.string.settings_note_typing), m.prefs.noteTypingFirst, a.setNoteTyping, last = true, id = SettingsId.NOTE_TYPING)
        }
        ChoiceCard(stringResource(R.string.snap_label), description = stringResource(R.string.settings_snap_desc), id = SettingsId.SNAP) {
            Segmented(listOf(0 to stringResource(R.string.snap_off), 1 to stringResource(R.string.snap_medium), 2 to stringResource(R.string.snap_strong)), ink.snap, a.setSnap)
        }
    }
}

@Composable
private fun CalibrateCard(ink: InkSettings, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val on = !ink.stylusOffset.isIdentity || !ink.fingerOffset.isIdentity
    val chip = StatusColors.on
    Row(
        Modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(c.surface).flash(SettingsId.CALIBRATE).soundClick(UiSound.Tap).clickable(onClick = onClick)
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
