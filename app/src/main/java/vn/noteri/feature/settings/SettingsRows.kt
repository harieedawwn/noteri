package vn.noteri.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick

/** Section heading (sentence case, no ALL-CAPS) + rounded group of rows. */
@Composable
fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    Text(title, style = NoteriTheme.type.label, color = c.ink2,
        modifier = Modifier.padding(top = Space.sectionTop, bottom = Space.s, start = Space.xs))
    Column(Modifier.fillMaxWidth().clip(Shapes.card).background(c.surface)) { content() }
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    chevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    sound: UiSound = UiSound.Tap,
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = NoteriTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = Sizes.touch + Space.s)
            .then(if (onClick != null) Modifier.soundClick(sound).clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Sizes.iconTile).background(c.surface2, Shapes.field), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(Sizes.iconSmall))
        }
        Text(title, style = NoteriTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = Space.m))
        if (value != null) Text(value, style = NoteriTheme.type.body, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.invoke()
        if (chevron && onClick != null && trailing == null) {
            Icon(NoteriIcons.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = Space.xs).size(Sizes.iconSmall))
        }
    }
}

@Composable
fun SettingsSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = NoteriTheme.colors
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
            uncheckedThumbColor = c.surface, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.line,
        ),
    )
}

/** Three-way segmented choice (used for the theme). */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Row(modifier.fillMaxWidth().clip(Shapes.field).background(c.surface2).padding(Space.xs)) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(
                Modifier.weight(1f).heightIn(min = Sizes.touchMin - Space.s).clip(RoundedCornerShape(percent = 50))
                    .background(if (on) c.surface else c.surface2).soundClick(UiSound.Tool).clickable { onSelect(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = NoteriTheme.type.label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (on) c.ink else c.ink2, maxLines = 1)
            }
        }
    }
}

@Composable
fun SettingsDivider() {
    Box(Modifier.fillMaxWidth().padding(start = Space.l + Sizes.iconTile + Space.m).size(Sizes.hairline).background(NoteriTheme.colors.line))
}
