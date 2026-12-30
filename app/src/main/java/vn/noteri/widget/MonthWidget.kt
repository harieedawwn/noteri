package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.calendar.weekNumber

/** What the month widget draws: the grid plus the ticker lines (already formatted). */
data class MonthData(val month: YearMonth, val weeks: List<List<DayCell>>, val ticker: List<String>, val tickerDate: LocalDate? = null)

/** "Tháng": the month in the user's colours with what is on each day in small text, a ticker line, week numbers and ‹ › buttons. */
class MonthWidget : NoteriWidget<MonthData>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): MonthData {
        val c = context.container; val today = LocalDate.now()
        val month = WidgetGrid.shown(today, c.widgetStyles.monthOffset(wid))
        val days = WidgetGrid.month(month, today, emptyMap(), emptyMap(), monday = style.mondayFirst).flatten().map { it.date }
        val snap = WidgetData.calendar(c, days)
        val items = WidgetData.ticker(c, today, style.attention)
        return MonthData(month, WidgetGrid.month(month, today, snap.marks, snap.labels, monday = style.mondayFirst, attention = style.attention, maxLabels = MAX_LABELS), MonthTicker.lines(context, items), items.firstOrNull()?.date)
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: MonthData) {
        val size = LocalSize.current; val s = style.textScale
        val ticker = d.ticker.isNotEmpty() && size.h >= TICKER_MIN
        val rowH = (size.h - 12f - HEAD_DP - WEEK_DP - (if (ticker) TICKER_DP else 0f)) / d.weeks.size.coerceAtLeast(1)
        val lines = fitRows(rowH - rowDp(NUMBER_SP, 1f) - 2f, rowDp(LABEL_SP, s), MAX_LABELS)
        val accent = pal.accentNow(context)
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(WidgetDims.d6)) {
                Row(GlanceModifier.fillMaxWidth().height(HEAD_DP.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(CalendarText.monthTitle(d.month), GlanceModifier.defaultWeight().padding(start = WidgetDims.d6), bold(pal.textP(), WidgetType.TITLE, s), maxLines = 1)
                    NavButton(NoteriIcons.Back, -1, pal); NavButton(NoteriIcons.Chevron, 1, pal)
                }
                if (ticker) {
                    // Tap = day peek of the first (nearest / pinned) item; the flipper itself has no click target.
                    val tap = d.tickerDate?.let { GlanceModifier.clickable(actionStartActivity(WidgetIntents.day(context, it))) } ?: GlanceModifier
                    Box(GlanceModifier.fillMaxWidth().height(TICKER_DP.dp).then(tap)) { AndroidRemoteViews(MonthTicker.ticker(context, d.ticker, (if (isNight(context)) pal.textNight else pal.textDay).toArgb()), GlanceModifier.fillMaxWidth()) }
                }
                Row(GlanceModifier.fillMaxWidth().height(WEEK_DP.dp)) {
                    if (style.weekNumbers) Box(GlanceModifier.width(WEEK_COL)) {}
                    for (l in CalendarText.weekdayShort(style.mondayFirst)) Text(l, GlanceModifier.defaultWeight(), textStyle(pal.text2P(), WidgetType.MICRO, 1f).copy(textAlign = TextAlign.Center), maxLines = 1)
                }
                for (week in d.weeks) Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    if (style.weekNumbers) Box(GlanceModifier.width(WEEK_COL).fillMaxHeight(), Alignment.TopCenter) { Text("${weekNumber(week.first().date, style.mondayFirst)}", style = textStyle(pal.text2P(), LABEL_SP, 1f), maxLines = 1) }
                    for (cell in week) DayTile(context, cell, pal, s, accent, style.attention, lines)
                }
            }
        }
    }

    @Composable
    private fun NavButton(icon: ImageVector, delta: Int, pal: WidgetPalette) =
        Box(GlanceModifier.size(WidgetDims.d40, HEAD_DP.dp).clickable(actionRunCallback<ShiftMonthCallback>(actionParametersOf(WidgetKeys.delta to delta))), Alignment.Center) { WidgetGlyph(icon, pal.text2P(), WidgetDims.d14) }

    /** One day: its colour fills the tile; an important day without a colour takes the accent and, when close, pulses. */
    @Composable
    private fun RowScope.DayTile(context: Context, cell: DayCell, pal: WidgetPalette, s: Float, accent: Color, pulse: Boolean, lines: Int) {
        val fill = dayFill(cell, accent); val strong = strongFill(cell)
        val on = fixed(onDayColor(fill ?: accent))
        Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(Sizes.hairline / 2).clickable(actionStartActivity(WidgetIntents.day(context, cell.date)))) {
            if (pulse && WidgetAttention.pulses(cell.heat)) AndroidRemoteViews(MonthTicker.pulse(context, accent.toArgb()), GlanceModifier.fillMaxSize())
            val outer = if (cell.isToday) GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d7).background(pal.accentP()).padding(WidgetDims.ring) else GlanceModifier.fillMaxSize()
            Box(outer) {
                val tile = GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d6)
                Column(if (fill != null) tile.background(fixed(fill)) else if (cell.isToday) tile.background(pal.bgP()) else tile, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${cell.date.dayOfMonth}", style = textStyle(if (strong) on else if (cell.inMonth) pal.textP() else pal.text2P(), NUMBER_SP, 1f, if (cell.isToday || strong) FontWeight.Bold else FontWeight.Medium), maxLines = 1)
                    val total = cell.labels.size
                    val shown = if (total > lines) (lines - 1).coerceAtLeast(0) else total
                    val ink = if (strong) on else if (cell.inMonth) pal.textP() else pal.text2P()
                    val each = if (shown == 0) 1 else (lines / shown).coerceIn(1, 4)
                    for (l in cell.labels.take(shown)) Text(l, GlanceModifier.fillMaxWidth().padding(horizontal = WidgetDims.d2), textStyle(ink, LABEL_SP, s).copy(textAlign = TextAlign.Center), maxLines = each)
                    if (total > shown && lines >= 1) Text(context.getString(R.string.widget_more_events, total - shown), style = textStyle(if (strong) on else pal.text2P(), LABEL_SP, s, FontWeight.Medium), maxLines = 1)
                }
                if (cell.flag) Box(GlanceModifier.fillMaxSize().padding(WidgetDims.d2), Alignment.TopEnd) {
                    Image(ImageProvider(R.drawable.widget_flag), context.getString(R.string.widget_flag_cd), GlanceModifier.size(WidgetDims.d7), colorFilter = ColorFilter.tint(if (strong) on else fixed(accent)))
                }
            }
        }
    }

    private companion object {
        val WEEK_COL = WidgetDims.d14
        const val MAX_LABELS = 7
        const val HEAD_DP = 24f
        const val WEEK_DP = 13f
        const val TICKER_DP = 16f
        const val TICKER_MIN = 200f
        const val NUMBER_SP = 10.5f
        const val LABEL_SP = 7.5f
    }
}
