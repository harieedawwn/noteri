package vn.noteri.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.design.DeskLevel
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.SettingsBento
import vn.noteri.core.design.SettingsDims
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.ThemeLook
import vn.noteri.core.design.Tone
import vn.noteri.core.design.miniDesk
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick

/** A tiny Noteri screen (title bar, two cards, dock pill) in [look], on its own desk. */
@Composable
fun MiniApp(look: ThemeLook, modifier: Modifier = Modifier, shape: Shape = Shapes.field) {
    val p = look.colors
    Box(modifier.clip(shape).miniDesk(look)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val r = CornerRadius(SettingsDims.miniCardRadius.toPx())
            drawRoundRect(p.ink, Offset(w * 0.10f, h * 0.12f), Size(w * 0.44f, SettingsDims.miniBarHeight.toPx()), CornerRadius(SettingsDims.miniBarRadius.toPx()))
            drawRoundRect(p.surface, Offset(w * 0.10f, h * 0.32f), Size(w * 0.34f, h * 0.34f), r)
            drawRoundRect(p.surface, Offset(w * 0.56f, h * 0.32f), Size(w * 0.34f, h * 0.46f), r)
            drawRoundRect(p.accent, Offset(w * 0.14f, h * 0.52f), Size(w * 0.18f, SettingsDims.miniBarHeight.toPx()), CornerRadius(SettingsDims.miniBarRadius.toPx()))
            val pillH = SettingsDims.miniPillHeight.toPx()
            drawRoundRect(p.surface2, Offset(w * 0.28f, h * 0.86f - pillH / 2), Size(w * 0.44f, pillH), CornerRadius(SettingsDims.miniPillRadius.toPx()))
            drawCircle(p.accent, pillH * 0.32f, Offset(w * 0.34f, h * 0.86f))
        }
    }
}

/**
 * A slider whose track shows its effect ([stops]: rainbow for hue, bare-to-tinted for strength). [value] is 0..1.
 * Drag or tap anywhere on the track; [onDone] fires when the finger lifts.
 */
@Composable
fun TrackSlider(value: Float, stops: List<Color>, onChange: (Float) -> Unit, onDone: () -> Unit, description: String, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    var width by remember { mutableStateOf(1) }
    fun at(x: Float) = (x / width).coerceIn(0f, 1f)
    // The pointer blocks below never restart, so they must call the newest lambdas: otherwise the hue slider keeps
    // reporting the strength it had when it was composed and pushes it back after the other slider moved.
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    Box(
        modifier.fillMaxWidth().height(SettingsBento.sliderHeight).onSizeChanged { width = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { change(at(it.x)); done() } }
            .pointerInput(Unit) { detectDragGestures(onDragEnd = { done() }, onDragCancel = { done() }) { ch, _ -> ch.consume(); change(at(ch.position.x)) } }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(SettingsBento.trackHeight).clip(Shapes.capsule).background(Brush.horizontalGradient(stops)))
        Canvas(Modifier.fillMaxSize()) {
            val r = SettingsBento.thumb.toPx() / 2
            val x = r + (size.width - 2 * r) * value.coerceIn(0f, 1f)
            drawCircle(Color.White, r, Offset(x, size.height / 2))
            drawCircle(c.ink.copy(alpha = 0.25f), r, Offset(x, size.height / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(Sizes.hairline.toPx()))
        }
    }
}

/** The rainbow of the hue track (0..360 in 13 stops, mid saturation). */
val HueStops: List<Color> = List(13) { Palettes.hsl(it * 30f, 0.75f, 0.55f) }

/** Twelve unnamed mini screenshots (4 × 3) plus the "Màu thuần" row; the chosen one is ringed in the accent. */
@Composable
fun PalettePicker(tone: Tone, prefs: AppPrefs, onPalette: (Int) -> Unit, onHue: (Float, Float) -> Unit) {
    val c = NoteriTheme.colors
    val desk = DeskLevel.of(prefs.desk)
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        for (row in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            for (col in 0 until 4) {
                val i = row * 4 + col
                Swatch(Palettes.look(tone, i, desk = desk), prefs.palette == i, stringResource(R.string.palette_n, i + 1), Modifier.weight(1f).height(SettingsBento.swatchHeight)) { onPalette(i) }
            }
        }
        val pure = prefs.palette == Palettes.PURE
        val look = Palettes.look(tone, Palettes.PURE, prefs.hue, prefs.strength, desk)
        Box(Modifier.fillMaxWidth().height(SettingsBento.pureHeight)) {
            Swatch(look, pure, stringResource(R.string.palette_pure), Modifier.fillMaxSize()) { onHue(prefs.hue, prefs.strength) }
            Box(Modifier.align(Alignment.Center).size(SettingsBento.thumb).background(Palettes.hsl(prefs.hue, 0.8f, 0.55f), CircleShape).border(Sizes.ring, c.surface, CircleShape))
        }
        if (pure) {
            TrackSlider(prefs.hue / 360f, HueStops, { onHue(it * 360f, prefs.strength) }, {}, stringResource(R.string.palette_hue))
            LabelText(stringResource(R.string.palette_strength))
            val lo = Palettes.look(tone, Palettes.PURE, prefs.hue, 0f).colors.bg
            val hi = Palettes.look(tone, Palettes.PURE, prefs.hue, 1f).colors.bg
            TrackSlider(prefs.strength, listOf(lo, hi), { onHue(prefs.hue, it) }, {}, stringResource(R.string.palette_strength))
        }
    }
}

/** "Nền": the three desks in the palette of the moment, side by side; tapping one changes the page behind at once. */
@Composable
fun DeskPicker(tone: Tone, prefs: AppPrefs, onDesk: (Int) -> Unit) {
    val names = listOf(R.string.desk_flat, R.string.desk_soft, R.string.desk_strong)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        for (level in DeskLevel.entries) {
            val on = prefs.desk == level.ordinal; val name = stringResource(names[level.ordinal])
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Swatch(Palettes.look(tone, prefs.palette, prefs.hue, prefs.strength, level), on, name, Modifier.fillMaxWidth().height(SettingsBento.deskHeight)) { onDesk(level.ordinal) }
                Text(name, style = NoteriTheme.type.label, color = if (on) NoteriTheme.colors.ink else NoteriTheme.colors.ink2)
            }
        }
    }
}

@Composable
private fun LabelText(s: String) = Text(s, style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2)

@Composable
private fun Swatch(look: ThemeLook, on: Boolean, name: String, modifier: Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(
        modifier.clip(Shapes.field).soundClick(UiSound.Tool).clickable(onClick = onClick)
            .semantics { selected = on; role = Role.RadioButton; contentDescription = name },
    ) {
        MiniApp(look, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().border(if (on) Sizes.ringBold else Sizes.hairline, if (on) c.accent else c.line, Shapes.field))
        if (on) Box(Modifier.align(Alignment.TopEnd).padding(SettingsDims.miniBarRadius).size(SettingsBento.fingerDot).background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(NoteriIcons.Check, null, tint = c.onAccent, modifier = Modifier.size(SettingsDims.miniPillHeight))
        }
    }
}
