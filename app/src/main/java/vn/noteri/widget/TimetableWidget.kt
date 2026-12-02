package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
}

/** "Thời khoá biểu": today's periods from the weekly timetable, the running one highlighted. */
class TimetableWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val now = LocalTime.now()
        val lines = TimetableLines.of(c.db.timetable().observeAll().first(), LocalDate.now(), now.hour * 60 + now.minute)
        provideContent { Content(context, style, lines) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, lines: List<TimetableLine>) {
        val pal = WidgetPalette.of(style)
        val s = style.textScale
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(Space.m).clickable(actionStartActivity(WidgetIntents.link(context, "noteri://today")))) {
                val d = LocalDate.now()
                Text("${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}", style = textStyle(pal.textP(), 14f, s, FontWeight.Bold))
                Spacer(GlanceModifier.size(Space.xs))
                if (lines.isEmpty()) Text(context.getString(R.string.widget_timetable_empty), style = textStyle(pal.text2P(), 12f, s))
                else LazyColumn(GlanceModifier.fillMaxSize()) { items(lines.size) { i -> Line(lines[i], pal, s) } }
            }
        }
    }

    @Composable
    private fun Line(l: TimetableLine, pal: WidgetPalette, s: Float) {
        val col = DayColors.all.getOrNull(l.slot.colorIndex)
        Row(GlanceModifier.fillMaxWidth().padding(vertical = WidgetDims.d3), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(Space.xs, Space.xl).cornerRadius(WidgetDims.d2).background(col?.let { fixed(it) } ?: pal.accentP())) {}
            Spacer(GlanceModifier.width(WidgetDims.d6))
            Column(GlanceModifier.defaultWeight()) {
                Text(l.slot.subject.ifBlank { "·" }, style = textStyle(pal.textP(), 13f, s, if (l.now) FontWeight.Bold else FontWeight.Medium), maxLines = 1)
                l.slot.room?.takeIf { it.isNotBlank() }?.let { Text(it, style = textStyle(pal.text2P(), 10f, s), maxLines = 1) }
            }
            Text("${TimetableLines.time(l.slot.start)}–${TimetableLines.time(l.slot.end)}", style = textStyle(if (l.now) pal.accentP() else pal.text2P(), 11f, s, if (l.now) FontWeight.Bold else FontWeight.Normal))
        }
    }
}
