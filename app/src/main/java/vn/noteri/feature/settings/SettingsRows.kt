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

/** Root row: coloured icon tile, title, one-line live [summary], chevron. */
@Composable
fun NavRow(icon: ImageVector, tile: Color, title: String, summary: String, last: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch + Space.m).soundClick(UiSound.Tap).clickable(onClick = onClick)
            .padding(start = Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Sizes.iconTile).background(tile, Shapes.field), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(Sizes.iconSmall))
        }
        Column(Modifier.weight(1f).padding(start = Space.m)) {
            Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch + Space.m - Sizes.hairline).padding(end = Space.l),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = Space.m)) {
                    Text(title, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    Text(summary, style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(NoteriIcons.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = Space.s).size(Sizes.iconSmall))
            }
            RowLine(!last)
        }
    }
}

/** Switch row: bold title, optional one-line explanation (only where the name is not enough). */
@Composable
fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, last: Boolean, description: String? = null) {
    val c = NoteriTheme.colors
    Column(Modifier.fillMaxWidth().soundClick(UiSound.Toggle).clickable { onChange(!checked) }.padding(start = Space.l)) {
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
fun ChoiceCard(title: String, modifier: Modifier = Modifier, description: String? = null, value: String? = null, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    Column(modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(c.surface).padding(Space.l)) {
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
) {
    val c = NoteriTheme.colors
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.soundClick(UiSound.Tap).clickable(onClick = onClick) else Modifier)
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

/** Theme picker card: three miniature app previews (Sáng / Tối / Tự động), the chosen one ringed in the accent. */
@Composable
fun ThemePicker(selected: ThemeMode, onPick: (ThemeMode) -> Unit, labels: Map<ThemeMode, String>) {
    val c = NoteriTheme.colors
    Row(Modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(c.surface).padding(Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        listOf(ThemeMode.Light, ThemeMode.Dark, ThemeMode.System).forEach { mode ->
            val on = mode == selected
            Column(
                Modifier.weight(1f).soundClick(UiSound.Tool).clickable { onPick(mode) }.semantics { this.selected = on; role = Role.RadioButton },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(THEME_PREVIEW_H).clip(Shapes.field)
                        .border(if (on) Sizes.ringBold else Sizes.hairline, if (on) c.accent else c.line, Shapes.field),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        when (mode) {
                            ThemeMode.Light -> drawMini(LightColors, 0f, size.width)
                            ThemeMode.Dark -> drawMini(DarkColors, 0f, size.width)
                            ThemeMode.System -> { drawMini(LightColors, 0f, size.width / 2); drawMini(DarkColors, size.width / 2, size.width) }
                        }
                    }
                }
                Text(labels.getValue(mode), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold),
                    color = if (on) c.accent else c.ink, maxLines = 1)
            }
        }
    }
}

private val THEME_PREVIEW_H = Sizes.touch * 2

/** A tiny page (title bar, two cards, dock pill) in palette [p], visible only between [from] and [to] px. */
private fun DrawScope.drawMini(p: NoteriColors, from: Float, to: Float) = clipRect(from, 0f, to, size.height) {
    val w = size.width; val h = size.height; val r = CornerRadius(SettingsDims.miniCardRadius.toPx())
    drawRect(p.bg)
    drawRoundRect(p.ink, Offset(w * 0.10f, h * 0.12f), Size(w * 0.44f, SettingsDims.miniBarHeight.toPx()), CornerRadius(SettingsDims.miniBarRadius.toPx()))
    drawRoundRect(p.surface, Offset(w * 0.10f, h * 0.32f), Size(w * 0.34f, h * 0.34f), r)
    drawRoundRect(p.surface, Offset(w * 0.56f, h * 0.32f), Size(w * 0.34f, h * 0.46f), r)
    drawRoundRect(p.surface, Offset(w * 0.28f, h * 0.86f - SettingsDims.miniPillHeight.toPx() / 2), Size(w * 0.44f, SettingsDims.miniPillHeight.toPx()), CornerRadius(SettingsDims.miniPillRadius.toPx()))
}

@Composable
fun SettingsDivider() = RowLine(true)
