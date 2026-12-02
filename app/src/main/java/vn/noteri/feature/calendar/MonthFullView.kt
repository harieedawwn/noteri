package vn.noteri.feature.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.today.longVi
import vn.noteri.feature.today.weekdayLabels
import java.time.LocalDate
import java.time.YearMonth

/** Tháng, kiểu "Đủ": 5–6 week rows filling the area; each cell shows the day number, its colour and up to 3 one-line chips. */
@Composable
fun MonthFullView(ctx: CalCtx, anchor: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val month = YearMonth.from(anchor)
    val weeks = remember(month, ctx.monday) { monthGrid(month, ctx.monday).chunked(DAYS_IN_WEEK) }
    val labels = weekdayLabels(ctx.monday)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val cellH = (maxHeight - CalendarDims.weekdayRowHeight) / weeks.size
        val lines = ((cellH - CalendarDims.dayNumberHeight - CalendarDims.cellPad * 2) / chipLineHeight()).toInt().coerceAtLeast(0)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(CalendarDims.weekdayRowHeight), verticalAlignment = Alignment.CenterVertically) {
                labels.forEach { Text(it, style = NoteriTheme.type.caption, color = NoteriTheme.colors.ink2, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f)) }
            }
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth().height(cellH)) {
                    week.forEach { d ->
                        MonthCell(ctx, d, d.month == month.month, d == anchor, lines, actions, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

const val DAYS_IN_WEEK = 7

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthCell(ctx: CalCtx, day: LocalDate, inMonth: Boolean, selected: Boolean, lines: Int, a: CalActions, modifier: Modifier) {
    val c = NoteriTheme.colors
    val mark = ctx.markOn(day)
    val chips = remember(ctx, day) { ctx.chipsOn(day) }
    val color = mark.fill()
    val important = mark?.important == true
    val strong = important
    val fill: Color = when {
        important -> color ?: c.accent
        color != null -> color.copy(alpha = SOFT_FILL)
        else -> Color.Transparent
    }
    val numColor = if (strong) onDayColor(fill) else c.ink
    val isToday = day == ctx.today
    val showCountdown = important && day >= ctx.today
    val count = visibleChipCount(chips.size, if (showCountdown) lines - 1 else lines)
    val cd = "${day.longVi()}${mark?.note?.let { ", $it" }.orEmpty()}"
    Column(
        modifier.padding(CalendarDims.cellGap).background(fill, RoundedCornerShape(CalendarDims.cellRadius))
            .then(if (selected) Modifier.background(c.ink.copy(alpha = SELECT_ALPHA), RoundedCornerShape(CalendarDims.cellRadius)) else Modifier)
            .alpha(if (inMonth) 1f else OUT_ALPHA)
            .combinedClickable(onClick = { a.onSelect(day) }, onLongClick = { a.onOpenDay(day) })
            .semantics { contentDescription = cd; this.selected = selected }
            .padding(CalendarDims.cellPad),
    ) {
        Row(Modifier.fillMaxWidth().height(CalendarDims.dayNumberHeight), verticalAlignment = Alignment.CenterVertically) {
            Text(
                day.dayOfMonth.toString(), style = NoteriTheme.type.label, maxLines = 1, textAlign = TextAlign.Center,
                color = if (isToday) c.onAccent else numColor,
                modifier = if (isToday) Modifier.size(CalendarDims.todayCircle).background(c.accent, CircleShape).wrapContentSize(Alignment.Center) else Modifier.padding(horizontal = CalendarDims.cellPad),
            )
        }
        if (showCountdown) Text(
            countdownLabel(countdownDays(ctx.today, day) ?: 0), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText), color = numColor, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = CalendarDims.cellPad),
        )
        chips.take(count).forEach { ChipLine(it, Modifier.padding(bottom = CalendarDims.cellGap), if (strong) numColor else null) }
        if (chips.size > count) Text(
            stringResource(R.string.cal_more, chips.size - count), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText),
            color = if (strong) numColor else c.ink2, maxLines = 1, modifier = Modifier.padding(horizontal = CalendarDims.cellPad),
        )
    }
}

private const val SOFT_FILL = 0.30f
private const val SELECT_ALPHA = 0.06f
private const val OUT_ALPHA = 0.45f

@Composable
fun countdownLabel(days: Int): String = when (days) {
    0 -> stringResource(R.string.cal_countdown_today)
    1 -> stringResource(R.string.cal_countdown_tomorrow)
    else -> stringResource(R.string.cal_countdown_days, days)
}
