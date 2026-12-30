package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.feature.calendar.slotsOn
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
}

/** "Thời khoá biểu": the running period with its time left, the next one with the wait, and the rest of the day when tall. */
class TimetableWidget : GlanceAppWidget() {
    override val sizeMode = responsive(2 to 2, 4 to 2, 2 to 3, 4 to 3, 4 to 4)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val now = LocalTime.now()
        val minute = now.hour * 60 + now.minute
        val lines = TimetableLines.of(c.db.timetable().observeAll().first(), LocalDate.now(), minute)
        val pal = context.widgetPalette(style)
        provideContent { Content(context, style, pal, lines, minute) }
    }

    @Composable
    internal fun Content(context: Context, style: WidgetStyle, pal: WidgetPalette, lines: List<TimetableLine>, minute: Int) {
        val size = LocalSize.current
        val g = size.grow(BASE_W, BASE_H) * style.textScale
        val running = lines.firstOrNull { it.now }
        val next = TimetableLines.next(lines, minute)
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(Space.m).clickable(actionStartActivity(WidgetIntents.link(context, "noteri://today")))) {
                val d = LocalDate.now()
                Text("${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}", style = textStyle(pal.textP(), 14f, g, FontWeight.Bold), maxLines = 1)
                Spacer(GlanceModifier.size(Space.xs))
                if (lines.isEmpty()) Text(context.getString(R.string.widget_timetable_empty), style = textStyle(pal.text2P(), 12f, g))
                else {
                    Status(context, pal, g, running, next, minute)
                    // Two rows tall shows only the status card; taller shows the whole day, finished periods dimmed.
                    if (size.rows >= 3) LazyColumn(GlanceModifier.fillMaxSize().padding(top = Space.xs)) { items(lines.size) { i -> Line(lines[i], pal, g, minute, size.cols >= 4) } }
                }
            }
        }
    }

    /** "Đang học: Toán · còn 25 phút" or "Tiết kế tiếp: Toán · sau 40 phút". */
    @Composable
    private fun Status(context: Context, pal: WidgetPalette, g: Float, running: TimetableLine?, next: TimetableLine?, minute: Int) {
        val shown = running ?: next
        if (shown == null) {
            Text(context.getString(R.string.widget_tt_done), style = textStyle(pal.text2P(), 12f, g))
            return
        }
        val col = DayColors.all.getOrNull(shown.slot.colorIndex)
        val title = context.getString(if (running != null) R.string.widget_tt_now else R.string.widget_tt_next)
        val wait = if (running != null) context.getString(R.string.widget_tt_left, span(context, running.slot.end - minute))
            else context.getString(R.string.widget_tt_in, span(context, shown.slot.start - minute))
        Row(GlanceModifier.fillMaxWidth().cornerRadius(WidgetDims.d14).background(pal.lineP()).padding(Space.s), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(Space.xs, Space.xxl).cornerRadius(WidgetDims.d2).background(col?.let { fixed(it) } ?: pal.accentP())) {}
            Spacer(GlanceModifier.width(Space.s))
            Column(GlanceModifier.defaultWeight()) {
                Text(title, style = textStyle(if (running != null) pal.accentP() else pal.text2P(), 10f, g, FontWeight.Bold), maxLines = 1)
                Text(shown.slot.subject.ifBlank { "·" }, style = textStyle(pal.textP(), 14f, g, FontWeight.Bold), maxLines = 1)
            }
            Text(wait, style = textStyle(pal.textP(), 12f, g, FontWeight.Medium), maxLines = 1)
        }
    }

    @Composable
    private fun Line(l: TimetableLine, pal: WidgetPalette, g: Float, minute: Int, wide: Boolean) {
        val col = DayColors.all.getOrNull(l.slot.colorIndex)
        val over = l.slot.end <= minute
        val text = if (over) pal.text2P() else pal.textP()
        Row(GlanceModifier.fillMaxWidth().padding(vertical = WidgetDims.d3), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(Space.xs, Space.xl).cornerRadius(WidgetDims.d2).background(col?.let { fixed(it) } ?: pal.accentP())) {}
            Spacer(GlanceModifier.width(WidgetDims.d6))
            Column(GlanceModifier.defaultWeight()) {
                Text(l.slot.subject.ifBlank { "·" }, style = textStyle(text, 13f, g, if (l.now) FontWeight.Bold else FontWeight.Medium), maxLines = 1)
                if (wide) l.slot.room?.takeIf { it.isNotBlank() }?.let { Text(it, style = textStyle(pal.text2P(), 10f, g), maxLines = 1) }
            }
            Text("${TimetableLines.time(l.slot.start)}–${TimetableLines.time(l.slot.end)}", style = textStyle(if (l.now) pal.accentP() else pal.text2P(), 11f, g, if (l.now) FontWeight.Bold else FontWeight.Normal))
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
        const val BASE_W = 110f
        const val BASE_H = 110f
    }
}
