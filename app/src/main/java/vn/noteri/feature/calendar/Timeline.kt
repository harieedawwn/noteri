package vn.noteri.feature.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.Todo
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.calendar.drag.HitTarget
import vn.noteri.feature.calendar.drag.TODO_MIN
import vn.noteri.feature.calendar.drag.eventKey
import vn.noteri.feature.calendar.drag.todoKey
import vn.noteri.feature.today.formatMinutes
import java.time.LocalDate
import java.time.LocalTime

const val HOURS_PER_DAY = 24
private const val MIN_PER_HOUR = 60f
private const val OPAQUE_ARGB = 0xFF000000.toInt()
private const val TILE_ALPHA = 0.20f
private const val SLOT_ALPHA = 0.10f
private const val TICK_MS = 60_000L
/** Shorter blocks have no room for a time line under the title. */
private const val TIME_LINE_MIN = 45
private const val MAX_LINES = 2
private const val MAX_LINES_COMPACT = 6

/** Total height of a 24 h timeline. */
val TimelineHeight: Dp get() = CalendarDims.hourHeight * HOURS_PER_DAY

fun Dp.forMinutes(min: Int): Dp = this * (min / MIN_PER_HOUR)

/** Hour lines; they stay put while the days slide over them. */
@Composable
fun HourLines(modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Canvas(modifier.fillMaxWidth().height(TimelineHeight)) {
        val step = CalendarDims.hourHeight.toPx()
        val x0 = CalendarDims.hourGutter.toPx()
        for (h in 0 until HOURS_PER_DAY) drawLine(c.line, Offset(x0, h * step), Offset(size.width, h * step), strokeWidth = Sizes.hairline.toPx())
    }
}

/** Hour labels in the left gutter. */
@Composable
fun HourLabels(modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Box(modifier.width(CalendarDims.hourGutter).height(TimelineHeight)) {
        for (h in 1 until HOURS_PER_DAY) {
            Text(
                formatMinutes(h * 60), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, softWrap = false,
                modifier = Modifier.fillMaxWidth().offset(y = CalendarDims.hourHeight * h - Space.s).padding(end = Space.xs),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

/** One block of the timeline: an event or a timed to-do. */
private class TimedItem(val key: String, val start: Int, val end: Int, val event: AgendaItem?, val todo: Todo?)

private fun timedItems(ctx: CalCtx, day: LocalDate): List<TimedItem> =
    ctx.eventsOn(day).mapNotNull { e -> minutesOn(e, day, ctx.zone)?.let { TimedItem(eventKey(e), it.first, it.second, e, null) } } +
        ctx.tasksOn(day).mapNotNull { t -> t.time?.let { TimedItem(todoKey(t), it, it + TODO_MIN, null, t) } }

/** Events, timed to-dos and faint timetable slots of one day; a now line on today. */
@Composable
fun DayBlocks(ctx: CalCtx, day: LocalDate, compact: Boolean, actions: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val timed = remember(ctx, day) { timedItems(ctx, day) }
    val slots = remember(ctx, day) { slotsOn(ctx.timetable, day) }
    val cols = remember(timed) { layoutColumns(timed.map { Block(it.key, it.start, it.end) }) }
    BoxWithConstraints(modifier.height(TimelineHeight).fillMaxWidth().target(HitTarget.Hours(day))) {
        slots.forEach { SlotBlock(it) }
        timed.forEach { b ->
            key(b.key) {
                val (col, n) = cols.getValue(b.key)
                val w = maxWidth / n
                val place = Modifier.offset(x = w * col, y = CalendarDims.hourHeight.forMinutes(b.start)).width(w)
                    .height(CalendarDims.hourHeight.forMinutes((b.end - b.start).coerceAtMost(HOURS_PER_DAY * 60 - b.start)))
                b.event?.let { EventBlock(it, day, b.start, b.end, ctx, compact, place, actions) }
                b.todo?.let { TodoBlock(it, day, compact, place, actions) }
            }
        }
        if (day == ctx.today) NowLine(c.accent, compact)
    }
}

@Composable
private fun SlotBlock(s: TimetableSlot) {
    val c = NoteriTheme.colors
    val tint = DayColors.all.getOrElse(s.colorIndex) { c.ink2 }
    Box(
        Modifier.offset(y = CalendarDims.hourHeight.forMinutes(s.start)).fillMaxWidth().height(CalendarDims.hourHeight.forMinutes(s.end - s.start))
            .padding(CalendarDims.cellGap).background(tint.copy(alpha = SLOT_ALPHA), RoundedCornerShape(CalendarDims.chipRadius)).padding(CalendarDims.cellPad),
    ) {
        Text(listOfNotNull(s.subject, s.room).joinToString(" · "), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText), color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EventBlock(e: AgendaItem, day: LocalDate, start: Int, end: Int, ctx: CalCtx, compact: Boolean, modifier: Modifier, actions: CalActions) {
    val c = NoteriTheme.colors
    val tint = Color(e.color or OPAQUE_ARGB)
    val shape = RoundedCornerShape(CalendarDims.chipRadius)
    Box(modifier.padding(CalendarDims.cellGap).dragEvent(e, day, ctx.zone).clip(shape).background(c.bg).background(tint.copy(alpha = TILE_ALPHA)).clickable { actions.onOpenEvent(e) }) {
        Box(Modifier.width(CalendarDims.chipBar).fillMaxHeight().background(tint, shape))
        Column(Modifier.padding(start = CalendarDims.chipBar + CalendarDims.cellPad, end = CalendarDims.cellPad)) {
            Text(e.title.ifBlank { "—" }, style = blockStyle(compact), color = c.ink, maxLines = titleLines(end - start, compact), overflow = TextOverflow.Ellipsis)
            if (!compact && end - start >= TIME_LINE_MIN) Text(formatMinutes(start) + " – " + formatMinutes(end % (HOURS_PER_DAY * 60)), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A to-do with a time: outlined, so it never reads as an event; struck through when done. */
@Composable
private fun TodoBlock(t: Todo, day: LocalDate, compact: Boolean, modifier: Modifier, actions: CalActions) {
    val c = NoteriTheme.colors
    val shape = RoundedCornerShape(CalendarDims.chipRadius)
    Box(
        modifier.padding(CalendarDims.cellGap).dragTodo(t, day).clip(shape).background(c.bg).border(Sizes.hairline, c.ink2, shape).clickable { actions.onOpenTodo(t) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            t.text.lineSequence().first(), style = blockStyle(compact).copy(textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None),
            color = if (t.done) c.ink2 else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = CalendarDims.chipBar),
        )
    }
}

@Composable
private fun blockStyle(compact: Boolean) = NoteriTheme.type.caption.copy(
    fontSize = if (compact) CalendarDims.chipText else NoteriTheme.type.caption.fontSize, lineHeight = if (compact) CalendarDims.chipLine else NoteriTheme.type.caption.lineHeight,
)

/** Title lines that fit a block of [minutes]: a cut-off line looks broken, an ellipsis does not. */
@Composable
private fun titleLines(minutes: Int, compact: Boolean): Int = with(LocalDensity.current) {
    val room = CalendarDims.hourHeight.forMinutes(minutes) - CalendarDims.cellGap * 2
    val line = blockStyle(compact).lineHeight.toDp()
    val time = if (!compact && minutes >= TIME_LINE_MIN) NoteriTheme.type.caption.lineHeight.toDp() else Sizes.none
    ((room - time) / line).toInt().coerceIn(1, if (compact) MAX_LINES_COMPACT else MAX_LINES)
}

@Composable
private fun NowLine(color: Color, compact: Boolean) {
    var minute by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) { while (true) { delay(TICK_MS); minute = LocalTime.now().let { it.hour * 60 + it.minute } } }
    Box(Modifier.offset(y = CalendarDims.hourHeight.forMinutes(minute)).fillMaxWidth().height(Sizes.ring).background(color)) {
        if (!compact) Box(Modifier.offset(x = -CalendarDims.nowDot / 2, y = -(CalendarDims.nowDot - Sizes.ring) / 2).size(CalendarDims.nowDot).background(color, CircleShape))
    }
}
