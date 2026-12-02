package vn.noteri.feature.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.formatMinutes
import java.time.LocalDate
import java.time.LocalTime

const val HOURS_PER_DAY = 24
private const val MIN_PER_HOUR = 60f
private const val OPAQUE_ARGB = 0xFF000000.toInt()
private const val TILE_ALPHA = 0.20f
private const val SLOT_ALPHA = 0.10f
private const val TICK_MS = 60_000L

/** Total height of a 24 h timeline. */
val TimelineHeight: Dp get() = CalendarDims.hourHeight * HOURS_PER_DAY

fun Dp.forMinutes(min: Int): Dp = this * (min / MIN_PER_HOUR)

/** Hour lines across the full width and the hour labels in the left gutter. */
@Composable
fun HourGrid(modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Box(modifier.fillMaxWidth().height(TimelineHeight)) {
        Canvas(Modifier.fillMaxSize()) {
            val step = CalendarDims.hourHeight.toPx()
            val x0 = CalendarDims.hourGutter.toPx()
            for (h in 0 until HOURS_PER_DAY) drawLine(c.line, androidx.compose.ui.geometry.Offset(x0, h * step), androidx.compose.ui.geometry.Offset(size.width, h * step), strokeWidth = Sizes.hairline.toPx())
        }
        for (h in 1 until HOURS_PER_DAY) {
            Text(
                formatMinutes(h * 60), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, softWrap = false,
                modifier = Modifier.width(CalendarDims.hourGutter).offset(y = CalendarDims.hourHeight * h - Space.s).padding(end = Space.xs),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

/** Events and faint timetable slots of one day, laid over a [HourGrid]-sized area; a now line on today. */
@Composable
fun DayBlocks(ctx: CalCtx, day: LocalDate, compact: Boolean, onEvent: (Long) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val timed = remember(ctx, day) { ctx.eventsOn(day).mapNotNull { e -> minutesOn(e, day, ctx.zone)?.let { e to it } } }
    val slots = remember(ctx, day) { slotsOn(ctx.timetable, day) }
    val cols = remember(timed) { layoutColumns(timed.map { (e, r) -> Block("${e.eventId}-${e.begin}", r.first, r.second) }) }
    BoxWithConstraints(modifier.fillMaxHeight().fillMaxWidth()) {
        slots.forEach { SlotBlock(it) }
        timed.forEach { (e, r) ->
            val (col, n) = cols.getValue("${e.eventId}-${e.begin}")
            val w = maxWidth / n
            EventBlock(e, r.first, r.second, ctx, compact, Modifier.offset(x = w * col, y = CalendarDims.hourHeight.forMinutes(r.first)).width(w).height(CalendarDims.hourHeight.forMinutes(r.second - r.first)), onEvent)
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
private fun EventBlock(e: AgendaItem, start: Int, end: Int, ctx: CalCtx, compact: Boolean, modifier: Modifier, onEvent: (Long) -> Unit) {
    val c = NoteriTheme.colors
    val tint = Color(e.color or OPAQUE_ARGB)
    Box(modifier.padding(CalendarDims.cellGap).background(c.bg, RoundedCornerShape(CalendarDims.chipRadius))
        .background(tint.copy(alpha = TILE_ALPHA), RoundedCornerShape(CalendarDims.chipRadius)).clickable { onEvent(e.eventId) }) {
        Box(Modifier.width(CalendarDims.chipBar).fillMaxHeight().background(tint, RoundedCornerShape(CalendarDims.chipRadius)))
        androidx.compose.foundation.layout.Column(Modifier.padding(start = CalendarDims.chipBar + CalendarDims.cellPad, end = CalendarDims.cellPad)) {
            Text(e.title.ifBlank { "—" }, style = NoteriTheme.type.caption.copy(fontSize = if (compact) CalendarDims.chipText else NoteriTheme.type.caption.fontSize), color = c.ink, maxLines = if (compact) 3 else 2, overflow = TextOverflow.Ellipsis)
            if (!compact) Text(formatMinutes(start) + " – " + formatMinutes(end % (HOURS_PER_DAY * 60)), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
        }
    }
}

@Composable
private fun NowLine(color: Color, compact: Boolean) {
    var minute by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) { while (true) { delay(TICK_MS); minute = LocalTime.now().let { it.hour * 60 + it.minute } } }
    Box(Modifier.offset(y = CalendarDims.hourHeight.forMinutes(minute)).fillMaxWidth().height(Sizes.ring).background(color)) {
        if (!compact) Box(Modifier.offset(x = -CalendarDims.nowDot / 2, y = -(CalendarDims.nowDot - Sizes.ring) / 2).size(CalendarDims.nowDot).background(color, CircleShape))
    }
}
