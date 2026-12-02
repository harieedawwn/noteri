package vn.noteri.feature.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.weekOf
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.today.longVi
import vn.noteri.feature.today.todosFor
import vn.noteri.feature.today.weekdayLabels
import java.time.LocalDate

/** Ngày: a 7-day strip, the next important day, all-day items, the hour timeline and the day's tasks. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayView(ctx: CalCtx, day: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val days = remember(day, ctx.monday) { weekOf(day, ctx.monday) }
    val labels = weekdayLabels(ctx.monday)
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs)) {
            days.forEachIndexed { i, d ->
                val fill = ctx.markOn(d).fill()
                val sel = d == day
                Column(
                    Modifier.weight(1f).combinedClickable(onClick = { actions.onSelect(d) }, onLongClick = { actions.onOpenDay(d) })
                        .semantics { contentDescription = d.longVi(); selected = sel }.padding(vertical = Space.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(labels[i], style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
                    Box(
                        Modifier.size(CalendarDims.dayStripCircle).background(if (d == ctx.today) c.accent else fill ?: Color.Transparent, CircleShape)
                            .then(if (sel) Modifier.border(Sizes.ring, c.accent, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { Text(d.dayOfMonth.toString(), style = NoteriTheme.type.body, maxLines = 1, color = when { d == ctx.today -> c.onAccent; fill != null -> onDayColor(fill); else -> c.ink }) }
                }
            }
        }
        ImportantBanner(ctx)
        val allDay = remember(ctx, day) { ctx.eventsOn(day).filter { it.allDay } }
        if (allDay.isNotEmpty()) Column(Modifier.padding(horizontal = Space.screen)) { allDay.forEach { EventRow(it, ctx.zone, { actions.onOpenEvent(it.eventId) }) } }
        val px = with(LocalDensity.current) { (CalendarDims.hourHeight * FIRST_HOUR).roundToPx() }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(px))) {
            Box(Modifier.fillMaxWidth().height(TimelineHeight)) {
                HourGrid()
                Row(Modifier.fillMaxSize()) {
                    Spacer(Modifier.width(CalendarDims.hourGutter))
                    DayBlocks(ctx, day, compact = false, onEvent = actions.onOpenEvent, modifier = Modifier.weight(1f))
                }
            }
            DayTasks(ctx, day, actions)
        }
    }
}

@Composable
private fun ImportantBanner(ctx: CalCtx) {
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

@Composable
private fun DayTasks(ctx: CalCtx, day: LocalDate, actions: CalActions) {
    val c = NoteriTheme.colors
    val tasks = remember(ctx, day) { todosFor(ctx.allTodos, day, ctx.today) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.m)) {
        Text(stringResource(R.string.cal_sheet_tasks), style = NoteriTheme.type.headline, color = c.ink)
        if (tasks.isEmpty()) Text(stringResource(R.string.cal_sheet_no_tasks), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.s))
        tasks.forEach { t -> TaskRow(t, { actions.onToggleTask(t) }) }
    }
}
