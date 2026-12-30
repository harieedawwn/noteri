package vn.noteri.feature.calendar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import vn.noteri.R
import vn.noteri.core.data.today.weekOf
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.calendar.drag.HitTarget
import vn.noteri.feature.today.todosFor
import java.time.LocalDate
import kotlin.math.roundToInt

/** First hour visible when the timeline opens (the screen shows about 07–21, the rest scrolls). */
const val FIRST_HOUR = 7

/** Ngày: the week strip, the next important day, then the hours of one day with its to-dos underneath. */
@Composable
fun DayView(ctx: CalCtx, day: LocalDate, actions: CalActions, scroll: ScrollState, modifier: Modifier = Modifier) {
    val pager = rememberPeriodPager(CalMode.DAY, day, ctx.monday, actions.onAnchor)
    val strip = rememberPeriodPager(CalMode.WEEK, day, ctx.monday, actions.onAnchor)
    Column(modifier.fillMaxSize().swipesPeriod(pager)) {
        PeriodPages(strip, Modifier.fillMaxWidth()) { start -> WeekdayRow(ctx, start, day, actions, Modifier.padding(horizontal = Space.xs)) }
        ImportantBanner(ctx)
        Hours(ctx, pager, actions, scroll, Modifier.weight(1f))
    }
}

/** Tuần: seven day columns under their weekday row. */
@Composable
fun WeekView(ctx: CalCtx, anchor: LocalDate, actions: CalActions, scroll: ScrollState, modifier: Modifier = Modifier) {
    val pager = rememberPeriodPager(CalMode.WEEK, anchor, ctx.monday, actions.onAnchor)
    Column(modifier.fillMaxSize().swipesPeriod(pager)) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(CalendarDims.hourGutter))
            PagesBeside(pager, Modifier.weight(1f)) { start -> WeekdayRow(ctx, start, anchor, actions) }
        }
        Hours(ctx, pager, actions, scroll, Modifier.weight(1f))
    }
}

/** Draws the pages of [pager] once more in another strip; they follow the same finger without a second pager. */
@Composable
private fun PagesBeside(pager: PeriodPager, modifier: Modifier, content: @Composable (LocalDate) -> Unit) {
    val s = pager.state
    val shown = s.currentPage
    Layout(
        content = { for (p in shown - 1..shown + 1) key(p) { Box { content(periodStart(pager.mode, p, pager.monday)) } } },
        modifier = modifier.clipToBounds(),
    ) { items, c ->
        val pages = items.map { it.measure(Constraints.fixedWidth(c.maxWidth)) }
        layout(c.maxWidth, pages.maxOf { it.height }) {
            pages.forEachIndexed { i, p -> p.placeWithLayer(x = 0, y = 0) { translationX = pageOffset(s, shown - 1 + i) * size.width } }
        }
    }
}

private fun pageOffset(s: androidx.compose.foundation.pager.PagerState, page: Int) = page - s.currentPage - s.currentPageOffsetFraction

/**
 * The hour grid shared by Ngày and Tuần. Hour lines and labels stay still, the days slide over them, and the vertical position
 * belongs to the screen, so it is the same on every page and in both views. The all-day row sits on top; while swiping between
 * days with a different number of all-day items the grid moves with the finger too.
 */
@Composable
private fun Hours(ctx: CalCtx, pager: PeriodPager, actions: CalActions, scroll: ScrollState, modifier: Modifier) {
    val c = NoteriTheme.colors
    val s = pager.state
    val shown = s.currentPage
    val week = pager.mode == CalMode.WEEK
    val drag = LocalCalendarDrag.current
    Layout(
        content = {
            Box(Modifier.onPlaced { co -> drag?.let { d -> d.hits.container?.takeIf { it.isAttached }?.let { d.hoursTop = it.localPositionOf(co, androidx.compose.ui.geometry.Offset.Zero).y } } }) {
                Column(Modifier.verticalScroll(scroll)) {
                    Box {
                        HourLines()
                        Row(Modifier.fillMaxWidth()) {
                            HourLabels()
                            PeriodPages(pager, Modifier.weight(1f)) { start -> HourPage(ctx, start, week, actions) }
                        }
                    }
                    // The grid is pushed down by the all-day row; this keeps its last hour reachable.
                    Spacer(Modifier.heightIn(min = CalendarDims.hourHeight * 2))
                }
            }
            for (p in shown - 1..shown + 1) key(p) { AllDayRow(ctx, periodStart(pager.mode, p, pager.monday), week, actions) }
            Text(
                stringResource(R.string.cal_week_all_day), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText, lineHeight = CalendarDims.chipLine),
                color = c.ink2, textAlign = TextAlign.End, maxLines = 2, modifier = Modifier.padding(end = Space.xs, top = CalendarDims.cellPad),
            )
        },
        modifier = modifier.fillMaxWidth().clipToBounds(),
    ) { m, cons ->
        val w = cons.maxWidth
        val h = cons.maxHeight
        val gutter = CalendarDims.hourGutter.roundToPx()
        val grid = m.first().measure(Constraints.fixed(w, h))
        val rows = m.subList(1, m.size - 1).map { it.measure(Constraints(minWidth = w - gutter, maxWidth = w - gutter)) }
        val label = m.last().measure(Constraints(minWidth = gutter, maxWidth = gutter, maxHeight = rows.maxOf { it.height }))
        layout(w, h) {
            // Read here, in placement: a swipe only moves layers, nothing is measured or composed again.
            val f = s.currentPageOffsetFraction
            val here = 1 + s.currentPage - shown
            val a = rows.getOrNull(here)?.height ?: 0
            val b = rows.getOrNull(if (f >= 0) here + 1 else here - 1)?.height ?: a
            val top = lerp(a.toFloat(), b.toFloat(), kotlin.math.abs(f))
            grid.placeWithLayer(0, top.roundToInt())
            rows.forEachIndexed { i, r ->
                r.placeWithLayer(gutter + (pageOffset(s, shown - 1 + i) * (w - gutter)).roundToInt(), 0) {
                    // The rows have no fill of their own (the desk shows through), so a taller neighbour is cut where the grid starts.
                    if (r.height > top) { clip = true; shape = TopPart(top) }
                }
            }
            label.placeWithLayer(0, 0) { alpha = if (label.height == 0) 0f else (top / label.height).coerceIn(0f, 1f) }
        }
    }
}

@Composable
private fun HourPage(ctx: CalCtx, start: LocalDate, week: Boolean, actions: CalActions) {
    if (week) Row(Modifier.fillMaxWidth()) {
        weekOf(start, ctx.monday).forEach { d -> DayBlocks(ctx, d, compact = true, actions = actions, modifier = Modifier.weight(1f)) }
    } else Column(Modifier.fillMaxWidth()) {
        DayBlocks(ctx, start, compact = false, actions = actions, modifier = Modifier.padding(end = Space.s))
        DayTasks(ctx, start, actions)
    }
}

/** All-day events, and in Tuần also the to-dos without a time and the day note. */
@Composable
private fun AllDayRow(ctx: CalCtx, start: LocalDate, week: Boolean, actions: CalActions) {
    if (!week) {
        val allDay = remember(ctx, start) { ctx.eventsOn(start).filter { it.allDay } }
        Column(Modifier.fillMaxWidth().heightIn(max = Sizes.touch * MAX_DAY_ROWS).target(HitTarget.AllDay(start)).verticalScroll(rememberScrollState()).padding(end = Space.screen)) {
            allDay.forEach { e -> key(e.eventId) { EventRow(e, ctx.zone, { actions.onOpenEvent(e) }, Modifier.dragEvent(e, start, ctx.zone), showTime = false) } }
        }
        return
    }
    val days = remember(start, ctx.monday) { weekOf(start, ctx.monday) }
    val perDay = remember(ctx, days) { days.map { d -> ctx.chipsOn(d).filter { it.time == null } } }
    Row(Modifier.fillMaxWidth().heightIn(min = CalendarDims.allDayRowMin).padding(vertical = CalendarDims.cellGap)) {
        days.forEachIndexed { i, d ->
            val chips = perDay[i]
            Column(Modifier.weight(1f).heightIn(min = CalendarDims.allDayRowMin).target(HitTarget.AllDay(d)).padding(horizontal = CalendarDims.cellGap)) {
                val n = visibleChipCount(chips.size, MAX_ALL_DAY)
                chips.take(n).forEach { ChipLine(it, Modifier.padding(bottom = CalendarDims.cellGap), day = d, zone = ctx.zone, actions = actions) }
                if (chips.size > n) MoreChips(chips.size - n) { actions.onTapDay(d) }
            }
        }
    }
}

/** The first [height] px of a layer. */
private data class TopPart(val height: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, height))
}

private const val MAX_ALL_DAY = 3
private const val MAX_DAY_ROWS = 2

@Composable
private fun DayTasks(ctx: CalCtx, day: LocalDate, actions: CalActions) {
    val c = NoteriTheme.colors
    val tasks = remember(ctx, day) { todosFor(ctx.allTodos, day, ctx.today) }
    Column(Modifier.fillMaxWidth().padding(end = Space.screen, top = Space.m, bottom = Space.m)) {
        Text(stringResource(R.string.cal_sheet_tasks), style = NoteriTheme.type.headline, color = c.ink)
        if (tasks.isEmpty()) Text(stringResource(R.string.cal_sheet_no_tasks), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.s))
        tasks.forEach { t -> key(t.id) { TaskRow(t, { actions.onToggleTask(t) }, Modifier.dragTodo(t, day), onOpen = { actions.onOpenTodo(t) }) } }
    }
}
