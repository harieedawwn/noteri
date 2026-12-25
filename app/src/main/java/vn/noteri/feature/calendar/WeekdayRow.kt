package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.weekOf
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.today.weekdayLabels
import java.time.LocalDate

/** Seven days with their weekday letters: the strip of Ngày and the header of Tuần. */
@Composable
fun WeekdayRow(ctx: CalCtx, start: LocalDate, selected: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val days = remember(start, ctx.monday) { weekOf(start, ctx.monday) }
    val labels = weekdayLabels(ctx.monday)
    Row(modifier.fillMaxWidth()) {
        days.forEachIndexed { i, d ->
            val mark = ctx.markOn(d)
            val fill = mark.fill()
            Column(
                Modifier.weight(1f).dayTarget(d, d == selected, actions, mark?.note).padding(vertical = Space.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(labels[i], style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
                DayCircle(d, d == selected, d == ctx.today, fill)
            }
        }
    }
}

/** Day number in a circle: today filled with the accent, a coloured day with its colour, the selected day ringed. */
@Composable
fun DayCircle(day: LocalDate, selected: Boolean, today: Boolean, fill: Color?, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Box(
        modifier.size(CalendarDims.dayStripCircle).then(if (selected) Modifier.border(Sizes.ring, c.accent, CircleShape) else Modifier)
            .padding(if (selected) Sizes.ring * 2 else Sizes.none)
            .background(if (today) c.accent else fill ?: Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(day.dayOfMonth.toString(), style = NoteriTheme.type.label, maxLines = 1, softWrap = false, color = when { today -> c.onAccent; fill != null -> onDayColor(fill); else -> c.ink }) }
}

/** The weekday letters above a month. */
@Composable
fun WeekdayLetters(monday: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        weekdayLabels(monday).forEach {
            Text(it, style = NoteriTheme.type.caption, color = NoteriTheme.colors.ink2, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
        }
    }
}

/** "Còn 12 ngày: Kiểm tra Lý" for the nearest important day. */
@Composable
fun ImportantBanner(ctx: CalCtx) {
    val c = NoteriTheme.colors
    val next = remember(ctx) { nextImportant(ctx.marks.values, ctx.today) } ?: return
    val (date, mark) = next
    val n = countdownDays(ctx.today, date) ?: return
    val name = mark.note?.lineSequence()?.first() ?: stringResource(R.string.cal_important_default)
    val fill = mark.fill() ?: c.accent
    Text(
        if (n == 0) stringResource(R.string.cal_important_banner_today, name) else stringResource(R.string.cal_important_banner, n, name),
        style = NoteriTheme.type.label, color = onDayColor(fill), maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.xs).background(fill, Shapes.field)
            .heightIn(min = Sizes.touchMin).padding(horizontal = Space.m, vertical = Space.m),
    )
}
