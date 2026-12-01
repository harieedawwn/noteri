package vn.noteri.widget

import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import vn.noteri.R
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.onDayColor
import java.time.LocalDate
import java.time.YearMonth

/** "Tháng": month grid with day colours, up to two labels per day, today ring and ‹ › buttons. */
class MonthWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val today = LocalDate.now()
        val month = WidgetGrid.shown(today, c.widgetStyles.monthOffset(wid))
        val days = WidgetGrid.month(month, today, emptyMap(), emptyMap()).flatten().map { it.date }
        val snap = WidgetData.calendar(c, days)
        val weeks = WidgetGrid.month(month, today, snap.marks, snap.labels)
        provideContent { Content(context, style, month, weeks) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, month: YearMonth, weeks: List<List<DayCell>>) {
        val pal = WidgetPalette.of(style)
        val s = style.textScale
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(Space.s)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NavButton("‹", -1, pal)
                    Text(CalendarText.monthTitle(month), GlanceModifier.defaultWeight(), textStyle(pal.textP(), 14f, s, FontWeight.Bold).copy(textAlign = TextAlign.Center))
                    NavButton("›", 1, pal)
                }
                Row(GlanceModifier.fillMaxWidth().padding(vertical = WidgetDims.d2)) {
                    for (l in CalendarText.weekdayShort()) Text(l, GlanceModifier.defaultWeight(), textStyle(pal.text2P(), 10f, s).copy(textAlign = TextAlign.Center))
                }
                for (week in weeks) Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    for (cell in week) DayTile(context, cell, pal, s, GlanceModifier.defaultWeight())
                }
            }
        }
    }

    @Composable
    private fun NavButton(glyph: String, delta: Int, pal: WidgetPalette) {
        Box(GlanceModifier.size(WidgetDims.d28).clickable(actionRunCallback<ShiftMonthCallback>(actionParametersOf(WidgetKeys.delta to delta))), Alignment.Center) {
            Text(glyph, style = textStyle(pal.textP(), 18f, 1f, FontWeight.Medium))
        }
    }
}

@Composable
internal fun DayTile(context: Context, cell: DayCell, pal: WidgetPalette, scale: Float, modifier: GlanceModifier) {
    val fill = cell.color?.let { DayColors.all.getOrNull(it) }
    val number = when {
        fill != null -> fixed(onDayColor(fill))
        cell.inMonth -> pal.textP()
        else -> pal.text2P()
    }
    val ring = cell.isToday
    Box(modifier.padding(Sizes.hairline).clickable(actionStartActivity(WidgetIntents.day(context, cell.date)))) {
        val inner = GlanceModifier.fillMaxSize().cornerRadius(Space.s).let { m ->
            if (fill != null) m.background(fixed(fill)) else m
        }
        val box = if (ring) GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d9).background(pal.accentP()).padding(WidgetDims.ring) else GlanceModifier.fillMaxSize()
        Box(box) {
            val innerBg = if (ring && fill == null) inner.background(pal.bgP()) else inner
            Column(innerBg.padding(horizontal = WidgetDims.d2, vertical = Sizes.hairline), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(cell.date.dayOfMonth.toString(), style = textStyle(number, 11f, scale, if (ring) FontWeight.Bold else FontWeight.Medium))
                for (l in cell.labels) Text(l, GlanceModifier.fillMaxWidth(), textStyle(if (fill != null) fixed(onDayColor(fill)) else pal.text2P(), 8f, scale).copy(textAlign = TextAlign.Center), maxLines = if (cell.labels.size == 1) 2 else 1)
            }
        }
    }
}
