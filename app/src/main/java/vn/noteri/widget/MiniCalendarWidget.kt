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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor
import java.time.LocalDate
import java.time.YearMonth

/** "Lịch nhỏ": today's date large on the left (when wide), a compact month on the right with heat and flags. */
class MiniCalendarWidget : GlanceAppWidget() {
    override val sizeMode = responsive(2 to 2, 4 to 2, 4 to 3, 5 to 3)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val days = WidgetGrid.month(month, today, emptyMap(), emptyMap(), monday = style.mondayFirst).flatten().map { it.date }
        val snap = WidgetData.calendar(c, days)
        val weeks = WidgetGrid.month(month, today, snap.marks, emptyMap(), 0, style.mondayFirst, style.attention)
        val pal = context.widgetPalette(style)
        provideContent { Content(context, style, pal, today, weeks) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, pal: WidgetPalette, today: LocalDate, weeks: List<List<DayCell>>) {
        val size = LocalSize.current
        val g = size.grow(BASE_W, BASE_H, MAX_GROW) * style.textScale
        val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val accent = if (night) pal.accentNight else pal.accentDay
        WidgetFrame(style, pal) {
            Row(GlanceModifier.fillMaxSize().padding(Space.s)) {
                if (size.cols >= 3) {
                    // The date column takes a share of the width and its number grows with the box height.
                    val numSp = (size.height.value * NUMBER_RATIO).coerceIn(NUMBER_MIN, NUMBER_MAX)
                    Column(GlanceModifier.fillMaxHeight().width((size.width * DATE_SHARE).coerceIn(WidgetDims.d72, WidgetDims.d150)).clickable(actionStartActivity(WidgetIntents.day(context, today))), Alignment.CenterVertically, Alignment.CenterHorizontally) {
                        Text(CalendarText.weekdayLong(today.dayOfWeek).replaceFirstChar { it.uppercase() }, style = textStyle(pal.accentP(), 12f, g, FontWeight.Bold), maxLines = 1)
                        Text(today.dayOfMonth.toString(), style = textStyle(pal.textP(), numSp, style.textScale, FontWeight.Bold), maxLines = 1)
                        Text(CalendarText.monthTitle(YearMonth.from(today)), style = textStyle(pal.text2P(), 11f, g), maxLines = 1)
                    }
                }
                Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(start = if (size.cols >= 3) Space.s else Sizes.none)) {
                    if (size.cols < 3) Text(CalendarText.monthTitle(YearMonth.from(today)), GlanceModifier.fillMaxWidth(), textStyle(pal.textP(), 11f, g, FontWeight.Bold).copy(textAlign = TextAlign.Center), maxLines = 1)
                    Row(GlanceModifier.fillMaxWidth()) {
                        for (l in CalendarText.weekdayShort(style.mondayFirst)) Text(l, GlanceModifier.defaultWeight(), textStyle(pal.text2P(), 8f, g).copy(textAlign = TextAlign.Center))
                    }
                    for (w in weeks) Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                        for (cell in w) Day(context, cell, pal, g, accent, if (size.rows <= 2) DAY_SP_SHORT else DAY_SP)
                    }
                }
            }
        }
    }

    @Composable
    private fun androidx.glance.layout.RowScope.Day(context: Context, cell: DayCell, pal: WidgetPalette, g: Float, accent: Color, daySp: Float) {
        Box(GlanceModifier.defaultWeight().fillMaxSize().clickable(actionStartActivity(WidgetIntents.day(context, cell.date))), Alignment.Center) {
            val base = cell.color?.let { DayColors.all.getOrNull(it) }
            val fill = heatFill(cell, base, accent)
            val strong = fill != null && (cell.heat == Heat.FULL || cell.heat == Heat.NONE)
            val txt = when {
                cell.isToday -> fixed(Color.White)
                strong -> fixed(onDayColor(base ?: accent))
                cell.inMonth -> pal.textP()
                else -> pal.text2P()
            }
            // Today is an accent pill; an important day is filled by its heat and a flagged one gets an accent ring.
            val m = GlanceModifier.cornerRadius(WidgetDims.d9).padding(horizontal = WidgetDims.d3)
            val pill = when {
                cell.isToday -> m.background(pal.accentP())
                fill != null -> m.background(fixed(fill))
                else -> m
            }
            val ring = if (cell.flag && !cell.isToday) GlanceModifier.cornerRadius(WidgetDims.d10).background(pal.accentP()).padding(WidgetDims.ring) else GlanceModifier
            Box(ring) { Box(pill) { Text(cell.date.dayOfMonth.toString(), style = textStyle(txt, daySp, g, if (cell.isToday || cell.heat == Heat.FULL) FontWeight.Bold else FontWeight.Normal)) } }
        }
    }

    private companion object {
        /** Two rows of cells leave ~13dp per week row, so the numbers shrink a little there. */
        const val DAY_SP = 10f
        const val DAY_SP_SHORT = 9f
        const val BASE_W = 250f
        const val BASE_H = 110f
        const val MAX_GROW = 1.4f
        const val NUMBER_RATIO = 0.34f
        const val NUMBER_MIN = 32f
        const val NUMBER_MAX = 72f
        const val DATE_SHARE = 0.32f
    }
}
