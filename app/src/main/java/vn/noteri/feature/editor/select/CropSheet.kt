package vn.noteri.feature.editor.select

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.feature.editor.objects.Crop
import vn.noteri.feature.library.NoteriSheet

/** "Cắt ảnh": keep a horizontal and a vertical range of the picture (as fractions of the original). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropSheet(start: Crop, onApply: (Crop) -> Unit, onDismiss: () -> Unit) {
    val c = NoteriTheme.colors
    var h by remember { mutableStateOf(start.l..start.r) }
    var v by remember { mutableStateOf(start.t..start.b) }
    val colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2)
    NoteriSheet(onDismiss, stringResource(R.string.sel_crop)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(stringResource(R.string.crop_h), style = NoteriTheme.type.headline, color = c.ink)
            RangeSlider(value = h, onValueChange = { h = it }, valueRange = 0f..1f, colors = colors,
                onValueChangeFinished = { onApply(Crop(h.start, v.start, h.endInclusive, v.endInclusive)) })
            Text(stringResource(R.string.crop_v), style = NoteriTheme.type.headline, color = c.ink)
            RangeSlider(value = v, onValueChange = { v = it }, valueRange = 0f..1f, colors = colors,
                onValueChangeFinished = { onApply(Crop(h.start, v.start, h.endInclusive, v.endInclusive)) })
        }
    }
}
