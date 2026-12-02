package vn.noteri.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import vn.noteri.core.design.SettingsDims
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.core.design.DarkColors
import vn.noteri.core.design.LightColors
import vn.noteri.core.design.NoteriColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick

/** Id of the row the search just jumped to; that row flashes once in the accent colour. */
val LocalHighlight = androidx.compose.runtime.compositionLocalOf<String?> { null }

@Composable
fun Modifier.flash(id: String?): Modifier {
    if (id == null || LocalHighlight.current != id) return this
    val a = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { a.animateTo(0f, vn.noteri.core.design.Motion.standard(vn.noteri.core.design.SettingsMotion.HIGHLIGHT_MS)) }
    val tint = NoteriTheme.colors.accent
    return this.drawBehind { drawRect(tint.copy(alpha = HIGHLIGHT_ALPHA * a.value)) }
}

private const val HIGHLIGHT_ALPHA = 0.18f

/** White rounded group of rows (docs/DESIGN.md "Cài đặt"): no section captions, rows carry their own titles. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(NoteriTheme.colors.surface)) { content() }
}

/** Hairline under the text part of a row (inset past the leading tile or padding). */
@Composable
private fun RowLine(show: Boolean) {
    if (show) Box(Modifier.fillMaxWidth().height(Sizes.hairline).background(NoteriTheme.colors.line))
}

/** Switch row: bold title, optional one-line explanation (only where the name is not enough). */
@Composable
fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, last: Boolean, description: String? = null, id: String? = null) {
    val c = NoteriTheme.colors
    Column(Modifier.fillMaxWidth().flash(id).soundClick(UiSound.Toggle).clickable { onChange(!checked) }.padding(start = Space.l)) {
        Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch + Space.m).padding(end = Space.l), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = Space.m)) {
                Text(title, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                if (description != null) Text(description, style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.xs))
            }
            Box(Modifier.padding(start = Space.m)) { SettingsSwitch(checked, onChange) }
        }
        RowLine(!last)
    }
}

/** A titled card holding a control that shows its effect (segmented choice, slider, picker). */
@Composable
fun ChoiceCard(title: String, modifier: Modifier = Modifier, description: String? = null, value: String? = null, id: String? = null, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    Column(modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(c.surface).flash(id).padding(Space.l)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, modifier = Modifier.weight(1f, fill = false))
            if (value != null) Text(value, style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(start = Space.m))
        }
        if (description != null) Text(description, style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.xs))
        Box(Modifier.padding(top = Space.m)) { content() }
    }
}

/** Plain action row on the neutral tile (backup, update check, permissions...). */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    chevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    last: Boolean = false,
    id: String? = null,
) {
    val c = NoteriTheme.colors
    Row(
        modifier.fillMaxWidth().flash(id).then(if (onClick != null) Modifier.soundClick(UiSound.Tap).clickable(onClick = onClick) else Modifier)
            .padding(start = Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Sizes.iconTile).background(c.surface2, Shapes.field), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(Sizes.iconSmall))
        }
        Column(Modifier.weight(1f).padding(start = Space.m)) {
            Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch + Space.m - Sizes.hairline).padding(end = Space.l), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = Space.m))
                if (value != null) Text(value, style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = Space.s))
                if (chevron && onClick != null) Icon(NoteriIcons.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = Space.s).size(Sizes.iconSmall))
            }
            RowLine(!last)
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

/** Segmented choice: the selected option sits on a raised pill. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Row(modifier.fillMaxWidth().clip(Shapes.field).background(c.surface2).padding(Space.xs)) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(
                Modifier.weight(1f).heightIn(min = Sizes.touchMin - Space.s).clip(RoundedCornerShape(percent = 50))
                    .background(if (on) c.surface else c.surface2).soundClick(UiSound.Tool).clickable { onSelect(v) }
                    .semantics { this.selected = on; role = Role.Tab },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = NoteriTheme.type.label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (on) c.ink else c.ink2, maxLines = 1)
            }
        }
    }
}

@Composable
fun SettingsDivider() = RowLine(true)

/** "Thêm" header: advanced items stay folded under it until opened (or until search jumps to one of them). */
@Composable
fun MoreSection(open: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.chip).soundClick(UiSound.Tap).clickable(onClick = onToggle)
            .heightIn(min = Sizes.touchMin).padding(horizontal = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(androidx.compose.ui.res.stringResource(vn.noteri.R.string.settings_more), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
            modifier = Modifier.weight(1f))
        Icon(if (open) NoteriIcons.ArrowUp else NoteriIcons.ArrowDown, null, tint = c.accent, modifier = Modifier.size(Sizes.iconSmall))
    }
    if (open) content()
}
