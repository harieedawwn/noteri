package vn.noteri.feature.calendar

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import java.time.LocalDate
import java.time.YearMonth

/** Tháng, kiểu "Gọn": a small month (day colour + dots) and, below, the agenda of the selected day; both can be swiped. */
@Composable
fun MonthCompactView(ctx: CalCtx, anchor: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val pager = rememberPeriodPager(CalMode.MONTH, anchor, ctx.monday, actions.onAnchor)
    Column(modifier.fillMaxSize().swipesPeriod(pager)) {
        WeekdayLetters(ctx.monday)
        PeriodPages(pager, Modifier.fillMaxWidth()) { first ->
            val month = YearMonth.from(first)
            val weeks = remember(month, ctx.monday) { monthPage(month, ctx.monday).chunked(DAYS_IN_WEEK) }
            Column(Modifier.fillMaxWidth()) {
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth().height(CalendarDims.compactMonthRow)) {
                        week.forEach { d -> CompactDay(ctx, d, d.month == month.month, d == anchor, actions, Modifier.weight(1f)) }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = Space.s).height(Sizes.hairline).background(c.line))
        AgendaPages(ctx, anchor, actions, Modifier.weight(1f))
    }
}

/** The agenda of the selected day; swiping it goes to the next or previous day. */
@Composable
fun AgendaPages(ctx: CalCtx, day: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val days = rememberPeriodPager(CalMode.DAY, day, ctx.monday, actions.onAnchor)
    PeriodPages(days, modifier.fillMaxWidth()) { d -> AgendaOfDay(ctx, d, actions) }
}

@Composable
private fun CompactDay(ctx: CalCtx, d: LocalDate, inMonth: Boolean, selected: Boolean, a: CalActions, modifier: Modifier) {
    val c = NoteriTheme.colors
    val mark = ctx.markOn(d)
    val hasEvent = ctx.eventsOn(d).isNotEmpty()
    val hasTask = ctx.tasksOn(d).isNotEmpty()
    Column(
        modifier.alpha(if (inMonth) 1f else OUT_ALPHA).dayTarget(d, selected, a, mark?.note),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        DayCircle(d, selected, d == ctx.today, mark.fill(), Modifier.size(CalendarDims.compactDay))
        Row(Modifier.height(CalendarDims.compactDot + CalendarDims.cellPad), horizontalArrangement = Arrangement.spacedBy(CalendarDims.cellGap * 2), verticalAlignment = Alignment.CenterVertically) {
            if (hasEvent) Box(Modifier.size(CalendarDims.compactDot).background(c.accent, CircleShape))
            if (hasTask || mark?.note != null) Box(Modifier.size(CalendarDims.compactDot).background(c.ink2, CircleShape))
        }
    }
}

private const val OUT_ALPHA = 0.45f
