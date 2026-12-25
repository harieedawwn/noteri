package vn.noteri.feature.calendar

import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Motion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.onDayColor
import java.time.LocalDate
import java.time.YearMonth

/**
 * Tháng, kiểu "Đủ": six week rows filling the area; each cell shows the day number, its colour and up to 3 one-line chips.
 * [covered] is the height hidden by the agenda sheet: the grid slides up just enough to keep the selected week in sight.
 */
@Composable
fun MonthFullView(ctx: CalCtx, anchor: LocalDate, actions: CalActions, covered: Dp, modifier: Modifier = Modifier) {
    val pager = rememberPeriodPager(CalMode.MONTH, anchor, ctx.monday, actions.onAnchor)
    Column(modifier.fillMaxSize().swipesPeriod(pager)) {
        WeekdayLetters(ctx.monday, Modifier.height(CalendarDims.weekdayRowHeight))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val cellH = maxHeight / MONTH_ROWS
            val row = monthPage(YearMonth.from(anchor), ctx.monday).indexOf(anchor) / DAYS_IN_WEEK
            val hidden = if (covered > Sizes.none) (cellH * (row + 1) - (maxHeight - covered)).coerceAtLeast(Sizes.none) else Sizes.none
            val px = with(LocalDensity.current) { hidden.toPx() }
            val lift by animateFloatAsState(px, if (NoteriTheme.reducedMotion) snap() else Motion.settle(), label = "monthLift")
            val lines = ((cellH - CalendarDims.dayNumberHeight - CalendarDims.cellPad * 2) / (chipLineHeight() + CalendarDims.cellGap)).toInt().coerceAtLeast(0)
            PeriodPages(pager, Modifier.fillMaxSize().graphicsLayer { translationY = -lift }) { first ->
                val month = YearMonth.from(first)
                val weeks = remember(month, ctx.monday) { monthPage(month, ctx.monday).chunked(DAYS_IN_WEEK) }
                Column(Modifier.fillMaxSize()) {
                    weeks.forEach { week ->
                        Row(Modifier.fillMaxWidth().height(cellH)) {
                            week.forEach { d -> MonthCell(ctx, d, d.month == month.month, d == anchor, lines, actions, Modifier.weight(1f).fillMaxHeight()) }
                        }
                    }
                }
            }
        }
    }
}

const val DAYS_IN_WEEK = 7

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
    Column(
        modifier.padding(CalendarDims.cellGap).background(fill, RoundedCornerShape(CalendarDims.cellRadius))
            .then(if (selected) Modifier.border(Sizes.ring, c.accent, RoundedCornerShape(CalendarDims.cellRadius)) else Modifier)
            .alpha(if (inMonth) 1f else OUT_ALPHA)
            .dayTarget(day, selected, a, mark?.note)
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
        chips.take(count).forEach { ChipLine(it, Modifier.padding(bottom = CalendarDims.cellGap), if (strong) numColor else null, day, ctx.zone) }
        if (chips.size > count) MoreChips(chips.size - count, if (strong) numColor else c.ink2)
    }
}

private const val SOFT_FILL = 0.30f
private const val OUT_ALPHA = 0.45f

@Composable
fun countdownLabel(days: Int): String = when (days) {
    0 -> stringResource(R.string.cal_countdown_today)
    1 -> stringResource(R.string.cal_countdown_tomorrow)
    else -> stringResource(R.string.cal_countdown_days, days)
}
