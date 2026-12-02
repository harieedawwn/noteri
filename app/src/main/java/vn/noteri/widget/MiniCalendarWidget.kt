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
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor
import java.time.LocalDate
import java.time.YearMonth

/** "Lịch nhỏ": today's date large on the left, a compact month on the right. Tapping a day opens its peek. */
class MiniCalendarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val days = WidgetGrid.month(month, today, emptyMap(), emptyMap(), monday = style.mondayFirst).flatten().map { it.date }
        val snap = WidgetData.calendar(c, days)
        val weeks = WidgetGrid.month(month, today, snap.marks, emptyMap(), 0, style.mondayFirst, style.attention)
        provideContent { Content(context, style, today, weeks) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, today: LocalDate, weeks: List<List<DayCell>>) {
        val pal = WidgetPalette.of(style)
        val s = style.textScale
        WidgetFrame(style, pal) {
            Row(GlanceModifier.fillMaxSize().padding(Space.m)) {
                Column(GlanceModifier.fillMaxHeight().width(WidgetDims.d96).clickable(actionStartActivity(WidgetIntents.day(context, today))), Alignment.CenterVertically, Alignment.CenterHorizontally) {
                    Text(CalendarText.weekdayLong(today.dayOfWeek).replaceFirstChar { it.uppercase() }, style = textStyle(pal.accentP(), 12f, s, FontWeight.Bold), maxLines = 1)
                    Text(today.dayOfMonth.toString(), style = textStyle(pal.textP(), 40f, s, FontWeight.Bold))
                    Text(CalendarText.monthTitle(YearMonth.from(today)), style = textStyle(pal.text2P(), 11f, s), maxLines = 1)
                }
                Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(start = Space.s)) {
                    Row(GlanceModifier.fillMaxWidth()) {
                        for (l in CalendarText.weekdayShort(style.mondayFirst)) Text(l, GlanceModifier.defaultWeight(), textStyle(pal.text2P(), 8f, s).copy(textAlign = TextAlign.Center))
                    }
                    for (w in weeks) Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                        for (cell in w) Box(GlanceModifier.defaultWeight().fillMaxSize().clickable(actionStartActivity(WidgetIntents.day(context, cell.date))), Alignment.Center) {
                            val fill = cell.color?.let { DayColors.all.getOrNull(it) }
                            val m = GlanceModifier.cornerRadius(WidgetDims.d9).padding(horizontal = WidgetDims.d3)
                            val txt = when {
                                cell.isToday -> fixed(androidx.compose.ui.graphics.Color.White)
                                fill != null -> fixed(onDayColor(fill))
                                cell.inMonth -> pal.textP()
                                else -> pal.text2P()
                            }
                            Box(if (cell.isToday) m.background(pal.accentP()) else if (fill != null) m.background(fixed(fill)) else m) {
                                Text(cell.date.dayOfMonth.toString(), style = textStyle(txt, 10f, s, if (cell.isToday) FontWeight.Bold else FontWeight.Normal))
                            }
                        }
                    }
                }
            }
        }
    }
}
