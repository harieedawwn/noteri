package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.feature.calendar.slotsOn
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import java.time.LocalDate
import java.time.LocalTime

/** One row of the timetable widget; [now] marks the period that is running right now. */
data class TimetableLine(val slot: TimetableSlot, val now: Boolean)

object TimetableLines {
    /** Today's periods in time order; the one containing [minute] (minutes since midnight) is flagged. */
    fun of(slots: List<TimetableSlot>, day: LocalDate, minute: Int): List<TimetableLine> =
        slotsOn(slots, day).map { TimetableLine(it, minute >= it.start && minute < it.end) }

    fun time(min: Int) = "%d:%02d".format(min / 60, min % 60)

    /** The next period that starts after [minute] (null when today's are over). */
    fun next(lines: List<TimetableLine>, minute: Int): TimetableLine? = lines.firstOrNull { it.slot.start > minute }

    /** The [room] rows worth showing: finished periods go first, then the far end of the day. */
    fun visible(lines: List<TimetableLine>, minute: Int, room: Int): List<TimetableLine> {
        if (lines.size <= room) return lines
        val over = lines.count { it.slot.end <= minute }
        return lines.drop(minOf(over, lines.size - room)).take(room)
    }
}

data class TimetableData(val lines: List<TimetableLine>, val minute: Int, val day: LocalDate = LocalDate.now())

/** "Thời khoá biểu": the whole school day as rows; the running period is lit and says how long is left, the next one says when. */
class TimetableWidget : NoteriWidget<TimetableData>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): TimetableData {
        val now = LocalTime.now(); val m = now.hour * 60 + now.minute; val d = LocalDate.now()
        return TimetableData(TimetableLines.of(context.container.db.timetable().observeAll().first(), d, m), m, d)
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: TimetableData) {
        val size = LocalSize.current; val s = style.textScale
        val narrow = size.w < NARROW
        val each = maxOf(rowDp(WidgetType.BODY, s) + LINE_GAP, LINE_MIN)
        val shown = TimetableLines.visible(d.lines, d.minute, fitRows(size.h - HEAD - EDGE, each, MAX_ROWS))
        val next = TimetableLines.next(d.lines, d.minute)
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(horizontal = WidgetDims.d10).padding(top = Space.xs).clickable(actionStartActivity(WidgetIntents.link(context, "noteri://today")))) {
                Row(GlanceModifier.fillMaxWidth().height(HEAD.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dayTitle(d.day, narrow), GlanceModifier.defaultWeight(), bold(pal.textP(), WidgetType.TITLE, s), maxLines = 1)
                    if (d.lines.isNotEmpty() && next == null && d.lines.none { it.now }) Text(context.getString(R.string.widget_tt_done_short), style = textStyle(pal.text2P(), WidgetType.SMALL, s), maxLines = 1)
                }
                if (d.lines.isEmpty()) Text(context.getString(R.string.widget_timetable_empty), style = textStyle(pal.text2P(), WidgetType.BODY, s))
                for (l in shown) Line(context, l, l === next, pal, s, d.minute, each, narrow)
            }
        }
    }

    @Composable
    private fun Line(context: Context, l: TimetableLine, next: Boolean, pal: WidgetPalette, s: Float, minute: Int, each: Float, narrow: Boolean) {
        val col = DayColors.all.getOrNull(l.slot.colorIndex)?.let { fixed(it) } ?: pal.accentP()
        val over = l.slot.end <= minute
        val row = GlanceModifier.fillMaxWidth().height(each.dp)
        Row((if (l.now) row.cornerRadius(WidgetDims.d6).background(pal.lineP()) else row).padding(end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Bar(col, (each - BAR_GAP).dp)
            Spacer(GlanceModifier.width(WidgetDims.d6))
            if (!narrow) Text(TimetableLines.time(l.slot.start), GlanceModifier.width(TIME_W), textStyle(pal.text2P(), WidgetType.SMALL, s), maxLines = 1)
            Text(l.slot.subject.ifBlank { "·" }, GlanceModifier.defaultWeight(), textStyle(if (over) pal.text2P() else pal.textP(), WidgetType.BODY, s, if (l.now) FontWeight.Bold else FontWeight.Medium), maxLines = 1)
            val room = l.slot.room?.takeIf { it.isNotBlank() }
            val tail = when {
                l.now -> context.getString(R.string.widget_tt_left, span(context, l.slot.end - minute))
                narrow -> TimetableLines.time(l.slot.start)
                next && room == null -> context.getString(R.string.widget_tt_in, span(context, l.slot.start - minute))
                else -> room
            }
            if (tail != null) Text(tail, GlanceModifier.padding(start = Space.xs), textStyle(if (l.now) pal.accentP() else pal.text2P(), WidgetType.SMALL, s, if (l.now) FontWeight.Bold else FontWeight.Normal), maxLines = 1)
        }
    }

    /** "25 phút", "1 giờ", "1 giờ 10 phút". */
    private fun span(context: Context, minutes: Int): String {
        val m = minutes.coerceAtLeast(1)
        return when {
            m < 60 -> context.getString(R.string.widget_minutes, m)
            m % 60 == 0 -> context.getString(R.string.widget_hours, m / 60)
            else -> context.getString(R.string.widget_hours_minutes, m / 60, m % 60)
        }
    }

    private companion object {
        const val NARROW = 190f
        const val HEAD = 26f
        const val EDGE = 10f
        const val LINE_GAP = 5f
        const val LINE_MIN = 21f
        const val BAR_GAP = 6f
        const val MAX_ROWS = 9
        val TIME_W = WidgetDims.d40
    }
}
