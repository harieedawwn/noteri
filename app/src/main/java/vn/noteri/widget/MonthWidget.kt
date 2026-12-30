package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.GlanceId
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.R
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.calendar.weekNumber
import java.time.LocalDate
import java.time.YearMonth

/** What the month widget draws: the grid plus the ticker lines (already formatted). */
data class MonthData(val month: YearMonth, val weeks: List<List<DayCell>>, val ticker: List<String>, val tickerDate: LocalDate? = null)

/** "Tháng": month grid with day colours, heat on important days, a ticker line, week numbers and ‹ › buttons. */
class MonthWidget : GlanceAppWidget() {
    override val sizeMode = responsive(3 to 3, 4 to 3, 4 to 4, 4 to 5, 5 to 5)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val today = LocalDate.now()
        val month = WidgetGrid.shown(today, c.widgetStyles.monthOffset(wid))
        val days = WidgetGrid.month(month, today, emptyMap(), emptyMap(), monday = style.mondayFirst).flatten().map { it.date }
        val snap = WidgetData.calendar(c, days)
        val weeks = WidgetGrid.month(month, today, snap.marks, snap.labels, monday = style.mondayFirst, attention = style.attention, maxLabels = MAX_LABELS)
        val items = WidgetData.ticker(c, today, style.attention)
        val ticker = MonthTicker.lines(context, items)
        val pal = context.widgetPalette(style)
        provideContent { Content(context, style, pal, MonthData(month, weeks, ticker, items.firstOrNull()?.date)) }
    }

    @Composable
    internal fun Content(context: Context, style: WidgetStyle, pal: WidgetPalette, d: MonthData) {
        val size = LocalSize.current
        val s = size.grow(BASE_W, BASE_H, MAX_GROW) * style.textScale
        // Labels per day from the height one week row gets: a row needs ~14dp for the number and ~10dp per label.
        val rowDp = (size.height.value - HEADER_DP - WEEKDAYS_DP - (if (d.ticker.isNotEmpty()) TICKER_DP else 0f)) / d.weeks.size.coerceAtLeast(1)
        val labels = ((rowDp - NUMBER_DP) / LABEL_DP).toInt().coerceIn(0, MAX_LABELS)
        val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val accent = if (night) pal.accentNight else pal.accentDay
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(Space.s)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NavButton("‹", -1, pal)
                    Text(CalendarText.monthTitle(d.month), GlanceModifier.defaultWeight(), textStyle(pal.textP(), 14f, s, FontWeight.Bold).copy(textAlign = TextAlign.Center))
                    NavButton("›", 1, pal)
                }
                if (d.ticker.isNotEmpty()) {
                    // Tap = day peek of the first (nearest / pinned) item; the flipper itself has no click target.
                    val tap = d.tickerDate?.let { GlanceModifier.clickable(actionStartActivity(WidgetIntents.day(context, it))) } ?: GlanceModifier
                    Box(GlanceModifier.fillMaxWidth().then(tap)) {
                        AndroidRemoteViews(MonthTicker.ticker(context, d.ticker, if (night) pal.textNight.toArgb() else pal.textDay.toArgb()), GlanceModifier.fillMaxWidth())
                    }
                }
                Row(GlanceModifier.fillMaxWidth().padding(vertical = WidgetDims.d2)) {
                    if (style.weekNumbers) Box(GlanceModifier.width(WEEK_COL)) {}
                    for (l in CalendarText.weekdayShort(style.mondayFirst)) Text(l, GlanceModifier.defaultWeight(), textStyle(pal.text2P(), 10f, s).copy(textAlign = TextAlign.Center))
                }
                for (week in d.weeks) Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    if (style.weekNumbers) Box(GlanceModifier.width(WEEK_COL).fillMaxSize(), Alignment.Center) {
                        Text(weekNumber(week.first().date, style.mondayFirst).toString(), style = textStyle(pal.text2P(), 8f, s))
                    }
                    for (cell in week) DayTile(context, cell, pal, s, GlanceModifier.defaultWeight(), accent, style.attention, labels)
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

    private companion object {
        val WEEK_COL = WidgetDims.d18
        const val MAX_LABELS = 8
        const val BASE_W = 250f
        const val BASE_H = 180f
        const val MAX_GROW = 1.4f
        const val HEADER_DP = 36f
        const val WEEKDAYS_DP = 16f
        const val TICKER_DP = 18f
        const val NUMBER_DP = 14f
        const val LABEL_DP = 10f
    }
}

/** One day tile. An important day's fill follows [DayCell.heat]; from FULL on it is opaque, white-on-colour, ringed and pulses. */
@Composable
internal fun DayTile(context: Context, cell: DayCell, pal: WidgetPalette, scale: Float, modifier: GlanceModifier, accent: Color, pulse: Boolean, maxLabels: Int = 2) {
    val base = cell.color?.let { DayColors.all.getOrNull(it) }
    val heat = cell.heat
    val fillColor: Color? = if (heat != Heat.NONE) (base ?: accent).copy(alpha = heat.alpha) else base
    val strong = fillColor != null && (heat == Heat.FULL || heat == Heat.NONE)
    val number = when {
        strong -> fixed(onDayColor((base ?: accent)))
        cell.inMonth -> pal.textP()
        else -> pal.text2P()
    }
    val ring = cell.isToday
    Box(modifier.padding(Sizes.hairline).clickable(actionStartActivity(WidgetIntents.day(context, cell.date)))) {
        if (pulse && WidgetAttention.pulses(heat)) AndroidRemoteViews(MonthTicker.pulse(context, accent.toArgb()), GlanceModifier.fillMaxSize())
        val inner = GlanceModifier.fillMaxSize().cornerRadius(Space.s).let { m -> if (fillColor != null) m.background(fixed(fillColor)) else m }
        val box = if (ring) GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d9).background(pal.accentP()).padding(WidgetDims.ring) else GlanceModifier.fillMaxSize()
        Box(box) {
            val innerBg = if (ring && fillColor == null) inner.background(pal.bgP()) else inner
            Column(innerBg.padding(horizontal = WidgetDims.d2, vertical = Sizes.hairline), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(cell.date.dayOfMonth.toString(), style = textStyle(number, 11f, scale, if (ring || heat == Heat.FULL) FontWeight.Bold else FontWeight.Medium))
                val sub = if (strong) fixed(onDayColor(base ?: accent)) else pal.text2P()
                // [maxLabels] is the number of text lines the cell has room for: few labels wrap onto several lines
                // instead of being cut, and what does not fit is counted ("+n") rather than silently dropped.
                val total = cell.labels.size
                val fit = minOf(total, maxLabels)
                val shown = if (total > fit || (total > 0 && fit == 0)) maxOf(fit - 1, 0) else fit
                val perLabel = if (shown == 0) 1 else (maxLabels / shown).coerceIn(1, 3)
                for (l in cell.labels.take(shown)) Text(l, GlanceModifier.fillMaxWidth(), textStyle(sub, 8f, scale).copy(textAlign = TextAlign.Center), maxLines = perLabel)
                if (total > shown && maxLabels >= 1) Text(context.getString(R.string.widget_more_events, total - shown), GlanceModifier.fillMaxWidth(), textStyle(sub, 8f, scale, FontWeight.Medium).copy(textAlign = TextAlign.Center), maxLines = 1)
            }
            if (cell.flag) Box(GlanceModifier.fillMaxSize().padding(WidgetDims.d2), Alignment.TopEnd) {
                Image(ImageProvider(R.drawable.widget_flag), context.getString(R.string.widget_flag_cd), GlanceModifier.size(WidgetDims.d9),
                    colorFilter = ColorFilter.tint(fixed(if (fillColor != null) onDayColor(base ?: accent) else accent)))
            }
        }
    }
}
