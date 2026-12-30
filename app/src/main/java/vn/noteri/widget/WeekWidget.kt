package vn.noteri.widget

import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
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
import androidx.glance.layout.RowScope
import androidx.compose.ui.graphics.Color
import vn.noteri.core.design.Sizes
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import vn.noteri.R
import vn.noteri.feature.calendar.weekNumber
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.onDayColor
import java.time.LocalDate

/** "Tuần" v2: month title and week number, seven columns split by thin dividers, today ringed, up to 3 events per day then "+n". */
class WeekWidget : GlanceAppWidget() {
    override val sizeMode = responsive(4 to 1, 4 to 2, 4 to 3, 4 to 4, 5 to 3)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val today = LocalDate.now()
        val days = WidgetGrid.week(today, today, emptyMap(), emptyMap(), style.mondayFirst).map { it.date }
        val snap = WidgetData.calendar(c, days)
        val week = WidgetGrid.week(today, today, snap.marks, snap.labels, style.mondayFirst, style.attention, MAX_LABELS)
        val pal = context.widgetPalette(style)
        provideContent { Content(context, style, pal, week) }
    }

    @Composable
    internal fun Content(context: Context, style: WidgetStyle, pal: WidgetPalette, week: List<DayCell>) {
        val size = LocalSize.current
        val g = size.grow(BASE_W, BASE_H, MAX_GROW) * style.textScale
        val headerRow = size.rows >= 2
        // Rows left under the date for events: each takes ~15dp; "+n" replaces the last one when more do not fit.
        // A tall box lets each event wrap onto two lines, so a title is read in full instead of cut after a few letters.
        val lines = if (size.height.value >= WRAP_MIN_DP) 2 else 1
        val room = ((size.height.value - (if (headerRow) HEADER_DP else 0f) - DAY_HEAD_DP) / (EVENT_DP * lines)).toInt().coerceIn(0, MAX_LABELS)
        val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val accent = if (night) pal.accentNight else pal.accentDay
        WidgetFrame(style, pal) {
          Column(GlanceModifier.fillMaxSize().padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d6)) {
            if (headerRow) Row(GlanceModifier.fillMaxWidth().padding(start = WidgetDims.d6, bottom = WidgetDims.d2), verticalAlignment = Alignment.CenterVertically) {
                Text(CalendarText.monthTitle(java.time.YearMonth.from(week.first().date)), GlanceModifier.defaultWeight(), textStyle(pal.textP(), 14f, g, FontWeight.Bold), maxLines = 1)
                Text(context.getString(R.string.widget_week_no, weekNumber(week.first().date, style.mondayFirst)), style = textStyle(pal.text2P(), 10f, g))
            }
            // Each day is defaultWeight() + fillMaxHeight(): fillMaxSize() here let the first column take the whole row in RemoteViews.
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                week.forEachIndexed { i, cell ->
                    if (i > 0) Box(GlanceModifier.width(Sizes.hairline).fillMaxHeight().padding(vertical = WidgetDims.d6).background(pal.lineP())) {}
                    Day(context, cell, pal, g, room, accent, lines)
                }
            }
          }
        }
    }

    @Composable
    private fun RowScope.Day(context: Context, cell: DayCell, pal: WidgetPalette, g: Float, room: Int, accent: Color, lines: Int) {
        val base = cell.color?.let { DayColors.all.getOrNull(it) }
        val fill = heatFill(cell, base, accent)
        val strong = fill != null && (cell.heat == Heat.FULL || cell.heat == Heat.NONE)
        val num = if (strong) fixed(onDayColor(base ?: accent)) else if (cell.isToday) pal.accentP() else pal.textP()
        Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = WidgetDims.d2).clickable(actionStartActivity(WidgetIntents.day(context, cell.date))), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(CalendarText.weekday(cell.date.dayOfWeek), style = textStyle(if (cell.isToday) pal.accentP() else pal.text2P(), 10f, g, if (cell.isToday) FontWeight.Bold else FontWeight.Normal))
            // Today wears an accent ring around its number; an important day is filled by its heat.
            val ring = if (cell.isToday) GlanceModifier.cornerRadius(WidgetDims.d10).background(pal.accentP()).padding(WidgetDims.ring) else GlanceModifier
            Box(GlanceModifier.padding(top = WidgetDims.d2, bottom = WidgetDims.d2)) {
                Box(ring) {
                    val pill = GlanceModifier.cornerRadius(WidgetDims.d10).padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d2 / 2)
                    Box(if (fill != null) pill.background(fixed(fill)) else if (cell.isToday) pill.background(pal.bgP()) else pill) {
                        Text(cell.date.dayOfMonth.toString(), style = textStyle(num, 13f, g, FontWeight.Bold))
                    }
                }
            }
            val shown = if (cell.labels.size > room && room >= 2) room - 1 else room
            for (l in cell.labels.take(shown)) Event(l, base, pal, g, lines)
            if (cell.labels.size > shown && room >= 1) Text(context.getString(R.string.widget_more_events, cell.labels.size - shown), style = textStyle(pal.text2P(), 9f, g, FontWeight.Medium))
        }
    }

    /** One event: a short colour bar and its title, one line. */
    @Composable
    private fun Event(label: String, base: Color?, pal: WidgetPalette, g: Float, lines: Int) {
        Row(GlanceModifier.fillMaxWidth().padding(top = WidgetDims.d2), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.width(WidgetDims.d3).height(WidgetDims.d10 * lines).cornerRadius(WidgetDims.d2).background(base?.let { fixed(it) } ?: pal.accentP())) {}
            Spacer(GlanceModifier.width(WidgetDims.d2))
            Text(label, GlanceModifier.defaultWeight(), textStyle(pal.textP(), 9f, g), maxLines = lines)
        }
    }

    private companion object {
        const val MAX_LABELS = 6
        const val BASE_W = 250f
        const val BASE_H = 110f
        const val MAX_GROW = 1.3f
        const val HEADER_DP = 24f
        const val DAY_HEAD_DP = 50f
        const val EVENT_DP = 15f
        const val WRAP_MIN_DP = 180f
    }
}

/** Labels the config screen preview shows under a day of the week widget. */
internal const val WEEK_LABELS = 2
