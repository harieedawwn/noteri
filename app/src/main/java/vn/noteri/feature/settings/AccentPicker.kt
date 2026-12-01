package vn.noteri.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.design.AccentPalette
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** Six preset swatches + "Tự chọn" (hue slider). Swatches show the contrast-safe colour for the current theme. */
@Composable
fun AccentPicker(prefs: AppPrefs, onPick: (index: Int, custom: Int) -> Unit) {
    val c = NoteriTheme.colors
    val base = remember(c.isDark) { if (c.isDark) vn.noteri.core.design.DarkColors else vn.noteri.core.design.LightColors }
    var hue by remember { mutableFloatStateOf(hueOf(prefs.customAccent)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.l).padding(bottom = Space.m)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            for (i in 0..AccentPalette.CUSTOM_INDEX) {
                val seed = when (i) { 0 -> null; AccentPalette.CUSTOM_INDEX -> customSeed(hue); else -> AccentPalette.presets[i] }
                val shown = seed?.let { AccentPalette.apply(base, it).accent } ?: base.accent
                val sel = prefs.accentIndex == i
                val name = if (i == AccentPalette.CUSTOM_INDEX) stringResource(R.string.settings_accent_custom) else stringResource(R.string.settings_accent) + " ${i + 1}"
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).clickable { onPick(i, customSeed(hue).toArgbInt()) }
                        .semantics { contentDescription = name }.border(if (sel) Sizes.swatchRing else Sizes.none, c.ink, CircleShape).padding(Sizes.swatchInset)
                        .background(shown, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (sel) Icon(NoteriIcons.Check, null, tint = AccentPalette.apply(base, seed ?: base.accent).onAccent, modifier = Modifier.size(Sizes.iconSmall)) }
            }
        }
        if (prefs.accentIndex == AccentPalette.CUSTOM_INDEX) {
            Text(stringResource(R.string.settings_accent_hue), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            Slider(hue, { hue = it }, valueRange = 0f..360f, onValueChangeFinished = { onPick(AccentPalette.CUSTOM_INDEX, customSeed(hue).toArgbInt()) },
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2))
        }
    }
}

private fun customSeed(hue: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.62f, 0.82f)))
private fun Color.toArgbInt() = toArgb()
private fun hueOf(argb: Int): Float = FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }[0]
