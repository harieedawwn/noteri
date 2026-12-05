package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import vn.noteri.R
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.LocalGearDot
import vn.noteri.core.sound.soundClick

/** Header of the Lịch tab: year + title, "Hôm nay", gear; then the Ngày | Tuần | Tháng control and the small square buttons. */
@Composable
fun CalendarHeader(
    year: Int, title: String, mode: CalMode, compact: Boolean, showToday: Boolean,
    onMode: (CalMode) -> Unit, onToday: () -> Unit, onSettings: () -> Unit, onStyle: () -> Unit, onTimetable: () -> Unit,
    modifier: Modifier = Modifier, onAccounts: (() -> Unit)? = null,
) {
    val c = NoteriTheme.colors
    Column(modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.screen)) {
        Row(Modifier.fillMaxWidth().padding(top = Space.s), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.cal_year, year), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.headerYear), color = c.ink2, maxLines = 1)
                Text(title, style = NoteriTheme.type.display, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            }
            if (showToday) Text(
                stringResource(R.string.cal_today), style = NoteriTheme.type.label, color = c.accent, maxLines = 1,
                modifier = Modifier.heightIn(min = Sizes.touchMin).soundClick().clickable(onClick = onToday).semantics { role = Role.Button }.padding(horizontal = Space.m).padding(top = Space.m),
            )
            Box(Modifier.size(Sizes.touch).soundClick().clickable(onClick = onSettings).semantics { role = Role.Button; contentDescription = "" }, contentAlignment = Alignment.Center) {
                Icon(NoteriIcons.Gear, stringResource(R.string.settings), tint = c.ink, modifier = Modifier.size(Sizes.icon))
                if (LocalGearDot.current) Box(Modifier.align(Alignment.TopEnd).padding(Space.m).size(Space.s).background(c.danger, CircleShape))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
            Segmented(mode, onMode, Modifier.weight(1f))
            if (mode == CalMode.MONTH) SquareButton(
                if (compact) NoteriIcons.Rect else NoteriIcons.Tidy,
                stringResource(if (compact) R.string.cal_style_to_full else R.string.cal_style_to_compact), onStyle,
            )
            if (onAccounts != null) SquareButton(NoteriIcons.Calendar, stringResource(R.string.cal_accounts_button), onAccounts)
            SquareButton(NoteriIcons.File, stringResource(R.string.cal_timetable), onTimetable)
        }
    }
}

@Composable
private fun SquareButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(
        Modifier.padding(start = Space.s).size(CalendarDims.squareButton).background(c.surface2, Shapes.button).soundClick().clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = c.ink, modifier = Modifier.size(Sizes.iconSmall)) }
}

@Composable
private fun Segmented(mode: CalMode, onMode: (CalMode) -> Unit, modifier: Modifier) {
    val c = NoteriTheme.colors
    val labels = listOf(CalMode.DAY to R.string.cal_mode_day, CalMode.WEEK to R.string.cal_mode_week, CalMode.MONTH to R.string.cal_mode_month)
    Row(modifier.height(CalendarDims.segmentHeight).background(c.surface2, Shapes.button).padding(CalendarDims.cellPad)) {
        labels.forEach { (m, res) ->
            val on = m == mode
            Box(
                Modifier.weight(1f).fillMaxWidth().height(CalendarDims.segmentHeight).background(if (on) c.surface else androidx.compose.ui.graphics.Color.Transparent, Shapes.field)
                    .then(if (on) Modifier.border(Sizes.hairline, c.line, Shapes.field) else Modifier)
                    .soundClick().clickable { onMode(m) }.semantics { role = Role.Tab; selected = on },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(res), style = NoteriTheme.type.label, color = if (on) c.ink else c.ink2, maxLines = 1, textAlign = TextAlign.Center) }
        }
    }
}
