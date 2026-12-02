package vn.noteri.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import vn.noteri.core.design.NoteriIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.SettingsBento
import vn.noteri.core.design.SettingsMotion
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick
import vn.noteri.feature.editor.input.GestureAction
import vn.noteri.feature.editor.input.GestureEngine
import vn.noteri.feature.editor.input.GestureMap
import vn.noteri.feature.editor.input.MultiTapDetector

private data class GestureRow(val fingers: Int, val double: Boolean)
private val Rows = listOf(GestureRow(2, false), GestureRow(3, false), GestureRow(4, false), GestureRow(2, true), GestureRow(3, true))

/** "Cử chỉ": a test pad that names the gesture it sees, then one row per gesture; tapping a row opens its action chips inline. */
@Composable
fun GesturesPage(m: SettingsModel, a: SettingsActions) {
    val map = GestureMap.parse(m.ink.gestureMap)
    var open by remember { mutableStateOf<GestureRow?>(null) }
    GesturePad(map, Modifier.settingsBounds(SettingsPage.Gestures))
    SettingsGroup {
        Rows.forEachIndexed { i, row ->
            val on = open == row
            val current = map.action(row.fingers, row.double)
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Sizes.touch + Space.m).soundClick(UiSound.Tap).clickable { open = if (on) null else row }
                        .semantics { selected = on; role = Role.Button }.padding(horizontal = Space.l),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    FingerGlyph(row, playing = on)
                    Column(Modifier.weight(1f).padding(vertical = Space.s)) {
                        Text(stringResource(if (row.double) R.string.gesture_double_n else R.string.gesture_tap_n, row.fingers),
                            style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = NoteriTheme.colors.ink)
                        Text(stringResource(current.label), style = NoteriTheme.type.label, color = NoteriTheme.colors.accent, maxLines = 2)
                    }
                    Icon(if (on) NoteriIcons.ArrowUp else NoteriIcons.ArrowDown, null, tint = NoteriTheme.colors.ink2, modifier = Modifier.size(Sizes.iconSmall))
                }
                if (on) FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = Space.l).padding(bottom = Space.m),
                    horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    GestureAction.entries.forEach { act ->
                        ActionChip(act, selected = act == current, onClick = { a.setGestureMap(map.with(row.fingers, row.double, act).encode()) })
                    }
                }
                if (i < Rows.lastIndex) Box(Modifier.fillMaxWidth().height(Sizes.hairline).background(NoteriTheme.colors.line))
            }
        }
    }
    SettingsGroup { SettingsRow(NoteriIcons.Undo, stringResource(R.string.gestures_reset), onClick = { a.setGestureMap("") }, chevron = false, last = true) }
}

@Composable
private fun ActionChip(a: GestureAction, selected: Boolean, onClick: (() -> Unit)? = null) {
    val c = NoteriTheme.colors
    Text(
        stringResource(a.label), style = NoteriTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = if (selected) c.onAccent else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = (if (onClick == null) Modifier.widthIn(max = SettingsBento.chipMax) else Modifier).clip(Shapes.capsule).background(if (selected) c.accent else c.surface2)
            .then(if (onClick != null) Modifier.soundClick(UiSound.Tool).clickable(onClick = onClick) else Modifier)
            .heightIn(min = Sizes.touchMin - Space.s).padding(horizontal = Space.m, vertical = Space.s),
    )
}

/** Dots for the finger count, pulsing twice (once per tap; double rows pulse in pairs) when the row opens. No idle loop. */
@Composable
private fun FingerGlyph(row: GestureRow, playing: Boolean) {
    val c = NoteriTheme.colors
    val phase = remember { Animatable(0f) }
    val reduced = NoteriTheme.reducedMotion
    LaunchedEffect(playing, reduced) {
        phase.snapTo(0f)
        if (playing && !reduced) phase.animateTo(2f, tween(SettingsMotion.GLYPH_CYCLE_MS * 2, easing = LinearEasing))
    }
    val f = phase.value % 1f
    val pulses = if (row.double) 2 else 1
    val p = if (!playing || phase.value >= 2f) 0f else kotlin.math.abs(kotlin.math.sin(f * pulses * Math.PI.toFloat()))
    Box(Modifier.width(SettingsBento.glyphWidth).height(SettingsBento.glyphHeight), Alignment.CenterStart) { FingerDots(row.fingers, c.accent, pulse = p) }
}

/** "Chạm thử bằng nhiều ngón": uses the same detector and engine as the editor, so what it names is what the page will do. */
@Composable
private fun GesturePad(map: GestureMap, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val engine = remember { GestureEngine() }
    var seen by remember { mutableStateOf<Pair<Int, List<GestureAction>>?>(null) }
    val mapNow by rememberUpdatedState(map)
    val slop = LocalViewConfiguration.current.touchSlop
    Box(
        modifier.padding(top = Space.s).fillMaxWidth().height(SettingsBento.padHeight).clip(Shapes.card).background(c.surface)
            .pointerInput(slop) {
                awaitEachGesture {
                    val d = MultiTapDetector(slop)
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val ids = HashMap<PointerId, Int>().apply { put(first.id, 0) }
                    d.down(first.uptimeMillis, 0, first.position.x, first.position.y, 1)
                    var now = first.uptimeMillis
                    do {
                        val ev = awaitPointerEvent()
                        val down = ev.changes.count { it.pressed }
                        for (ch in ev.changes) {
                            now = ch.uptimeMillis
                            if (ch.changedToDown()) { val i = ids.size; ids[ch.id] = i; d.down(ch.uptimeMillis, i, ch.position.x, ch.position.y, down) }
                            else if (ch.pressed) ids[ch.id]?.let { d.move(it, ch.position.x, ch.position.y) }
                        }
                    } while (ev.changes.any { it.pressed })
                    val n = d.up(now)
                    if (n >= 2) seen = n to engine.tap(n, now, mapNow)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val s = seen
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s), modifier = Modifier.padding(Space.l)) {
            if (s == null) {
                Text(stringResource(R.string.gestures_pad), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, textAlign = TextAlign.Center)
                Text(stringResource(R.string.gestures_pad_hint), style = NoteriTheme.type.caption, color = c.ink2, textAlign = TextAlign.Center)
            } else {
                FingerDots(s.first, c.accent)
                val none = stringResource(GestureAction.NONE.label)
                val names = s.second.joinToString(" › ") { ctx.getString(it.label) }.ifEmpty { none }
                Text(stringResource(R.string.gestures_seen, s.first, names),
                    style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, textAlign = TextAlign.Center)
            }
        }
    }
}
