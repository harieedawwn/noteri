package vn.noteri.feature.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.today.longVi
import vn.noteri.feature.today.todosFor
import vn.noteri.feature.today.weekdayLabels
import java.time.LocalDate
import java.time.YearMonth

/** Tháng, kiểu "Gọn": a small month (day colour + dots) and, below, the agenda of the selected day. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthCompactView(ctx: CalCtx, anchor: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val month = YearMonth.from(anchor)
    val weeks = remember(month, ctx.monday) { monthGrid(month, ctx.monday).chunked(DAYS_IN_WEEK) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth()) {
            weekdayLabels(ctx.monday).forEach { Text(it, style = NoteriTheme.type.caption, color = c.ink2, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f)) }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth().height(CalendarDims.compactMonthRow)) {
                week.forEach { d -> CompactDay(ctx, d, d.month == month.month, d == anchor, actions, Modifier.weight(1f)) }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = Space.s).height(Sizes.hairline).background(c.line))
        AgendaOfDay(ctx, anchor, actions, Modifier.weight(1f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactDay(ctx: CalCtx, d: LocalDate, inMonth: Boolean, selected: Boolean, a: CalActions, modifier: Modifier) {
    val c = NoteriTheme.colors
    val mark = ctx.markOn(d)
    val color = mark.fill()
    val isToday = d == ctx.today
    val hasEvent = ctx.eventsOn(d).isNotEmpty()
    val hasTask = ctx.tasksOn(d).isNotEmpty()
    val circle = when {
        isToday -> c.accent
        color != null -> color
        else -> androidx.compose.ui.graphics.Color.Transparent
    }
    val text = when { isToday -> c.onAccent; color != null -> onDayColor(color); else -> c.ink }
    Column(
        modifier.alpha(if (inMonth) 1f else OUT_ALPHA).combinedClickable(onClick = { a.onSelect(d) }, onLongClick = { a.onOpenDay(d) })
            .semantics { contentDescription = d.longVi(); this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(CalendarDims.dayStripCircle - Space.xs).background(circle, CircleShape)
                .then(if (selected) Modifier.border(Sizes.ring, c.accent, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Text(d.dayOfMonth.toString(), style = NoteriTheme.type.label, color = text, maxLines = 1) }
        Row(Modifier.height(CalendarDims.compactDot + Space.xs), horizontalArrangement = Arrangement.spacedBy(CalendarDims.cellGap * 2), verticalAlignment = Alignment.CenterVertically) {
            if (hasEvent) Box(Modifier.size(CalendarDims.compactDot).background(c.accent, CircleShape))
            if (hasTask || mark?.note != null) Box(Modifier.size(CalendarDims.compactDot).background(c.ink2, CircleShape))
        }
    }
}

private const val OUT_ALPHA = 0.45f

/** Events (colour bar + time), tasks (check circles) and the day note of [day]. */
@Composable
fun AgendaOfDay(ctx: CalCtx, day: LocalDate, a: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val events = ctx.eventsOn(day)
    val tasks = remember(ctx, day) { todosFor(ctx.allTodos, day, ctx.today) }
    val note = ctx.markOn(day)?.note
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Space.screen)) {
        if (events.isEmpty() && tasks.isEmpty() && note == null) {
            Text(stringResource(R.string.cal_agenda_empty), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.l))
        }
        events.forEach { EventRow(it, ctx.zone, { a.onOpenEvent(it.eventId) }) }
        tasks.forEach { t -> TaskRow(t, { a.onToggleTask(t) }) }
        note?.let { Text(it, style = NoteriTheme.type.body.copy(fontStyle = FontStyle.Italic), color = c.ink2, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = Space.s)) }
    }
}
