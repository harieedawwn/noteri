package vn.noteri.widget

import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxHeight
import vn.noteri.R
import vn.noteri.feature.calendar.weekNumber
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.onDayColor
import java.time.LocalDate

/** "Tuần": seven columns for this week, day colour, the top item of each day with a colour bar. */
class WeekWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val today = LocalDate.now()
        val days = WidgetGrid.week(today, today, emptyMap(), emptyMap(), style.mondayFirst).map { it.date }
        val snap = WidgetData.calendar(c, days)
        val week = WidgetGrid.week(today, today, snap.marks, snap.labels, style.mondayFirst, false)
        provideContent { Content(context, style, week) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, week: List<DayCell>) {
        val pal = WidgetPalette.of(style)
        val s = style.textScale
        WidgetFrame(style, pal) {
          Column(GlanceModifier.fillMaxSize().padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d6)) {
            // Month title over the week (P26, like the user's reference); the week number sits on the right.
            Row(GlanceModifier.fillMaxWidth().padding(start = WidgetDims.d6, bottom = WidgetDims.d6), verticalAlignment = Alignment.CenterVertically) {
                Text(CalendarText.monthTitle(java.time.YearMonth.from(week.first().date)), GlanceModifier.defaultWeight(), textStyle(pal.textP(), 14f, s, FontWeight.Bold))
                Text(context.getString(R.string.widget_week_no, weekNumber(week.first().date, style.mondayFirst)), style = textStyle(pal.text2P(), 10f, s))
            }
            // Each day is defaultWeight() + fillMaxHeight(): fillMaxSize() here let the first column take the whole
            // row in RemoteViews, so only "T2" showed.
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (cell in week) {
                    val fill = cell.color?.let { DayColors.all.getOrNull(it) }
                    val num = if (fill != null) fixed(onDayColor(fill)) else if (cell.isToday) pal.accentP() else pal.textP()
                    Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = WidgetDims.d2).clickable(actionStartActivity(WidgetIntents.day(context, cell.date))), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(CalendarText.weekday(cell.date.dayOfWeek), style = textStyle(pal.text2P(), 10f, s))
                        Box(GlanceModifier.padding(top = WidgetDims.d2, bottom = WidgetDims.d2 / 2)) {
                            val m = GlanceModifier.cornerRadius(WidgetDims.d10).padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d2 / 2)
                            Box(if (fill != null) m.background(fixed(fill)) else if (cell.isToday) m.background(pal.lineP()) else m) {
                                Text(cell.date.dayOfMonth.toString(), style = textStyle(num, 13f, s, FontWeight.Bold))
                            }
                        }
                        if (cell.labels.isNotEmpty()) {
                            Box(GlanceModifier.fillMaxWidth().height(WidgetDims.d3).cornerRadius(WidgetDims.d2).background(fill?.let { fixed(it) } ?: pal.accentP())) {}
                            for (l in cell.labels.take(WEEK_LABELS)) {
                                Text(l, GlanceModifier.fillMaxWidth().padding(top = WidgetDims.d2), textStyle(pal.textP(), 9f, s).copy(textAlign = TextAlign.Center), maxLines = 3)
                            }
                        }
                    }
                }
            }
          }
        }
    }
}

/** Labels shown under a day in the week widget (events first, then to-dos); each wraps up to 3 lines. */
internal const val WEEK_LABELS = 2
