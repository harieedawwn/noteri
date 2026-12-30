package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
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
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor

/** The month grid and today's labels. */
data class MiniData(val today: LocalDate, val weeks: List<List<DayCell>>, val labels: List<String>)

/** "Lịch nhỏ": the whole month in its colours; when wide, today's date and what is on it stand beside. */
class MiniCalendarWidget : NoteriWidget<MiniData>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): MiniData {
        val today = LocalDate.now(); val month = YearMonth.from(today)
        val days = WidgetGrid.month(month, today, emptyMap(), emptyMap(), monday = style.mondayFirst).flatten().map { it.date }
        val snap = WidgetData.calendar(context.container, days)
        return MiniData(today, WidgetGrid.month(month, today, snap.marks, emptyMap(), 0, style.mondayFirst, style.attention), snap.labels[today].orEmpty())
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: MiniData) {
        val size = LocalSize.current; val s = style.textScale
        val wide = size.w >= WIDE
        val sideW = (size.w * SIDE_SHARE).coerceIn(76f, 170f)
        val gridW = if (wide) size.w - sideW - 24f else size.w - 14f
        val headDp = if (wide) 0f else rowDp(WidgetType.SMALL, s)
        val rowH = (size.h - 14f - headDp - rowDp(WidgetType.MICRO, 1f)) / d.weeks.size
        val sp = minOf(rowH / 1.5f, gridW / 7 / 1.9f).coerceIn(7f, 13f)
        WidgetFrame(style, pal) {
            Row(GlanceModifier.fillMaxSize().padding(WidgetDims.d7)) {
                if (wide) Side(context, pal, d, s, size, sideW)
                Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(start = if (wide) Space.s else Sizes.none)) {
                    if (!wide) Text(CalendarText.monthTitle(YearMonth.from(d.today)), GlanceModifier.fillMaxWidth(), bold(pal.textP(), WidgetType.SMALL, s).copy(textAlign = TextAlign.Center), maxLines = 1)
                    Row(GlanceModifier.fillMaxWidth()) { for (l in CalendarText.weekdayShort(style.mondayFirst)) Text(l, GlanceModifier.defaultWeight(), textStyle(pal.text2P(), WidgetType.MICRO - 0.5f).copy(textAlign = TextAlign.Center), maxLines = 1) }
                    for (w in d.weeks) Row(GlanceModifier.fillMaxWidth().defaultWeight()) { for (cell in w) Day(context, cell, pal, sp, pal.accentNow(context), gridW / 7 < TIGHT) }
                }
            }
        }
    }

    @Composable
    private fun Side(context: Context, pal: WidgetPalette, d: MiniData, s: Float, size: DpSize, w: Float) {
        val numSp = (size.h * 0.24f).coerceIn(24f, 46f)
        val line = rowDp(WidgetType.SMALL, s)
        val room = fitRows(size.h - 18f - line - numSp * 1.25f, line, 6)
        Column(GlanceModifier.width(w.dp).fillMaxHeight().padding(start = WidgetDims.d3).clickable(actionStartActivity(WidgetIntents.day(context, d.today)))) {
            Text(CalendarText.weekdayLong(d.today.dayOfWeek).replaceFirstChar { it.uppercase() }, style = bold(pal.accentP(), WidgetType.SMALL, s), maxLines = 1)
            Text("${d.today.dayOfMonth}", style = bold(pal.textP(), numSp, 1f), maxLines = 1)
            if (d.labels.isEmpty()) Text(CalendarText.monthTitle(YearMonth.from(d.today)), style = textStyle(pal.text2P(), WidgetType.SMALL, s), maxLines = 1)
            for (l in d.labels.take(room)) Text(l, style = textStyle(pal.textP(), WidgetType.SMALL, s), maxLines = 1)
        }
    }

    @Composable
    private fun RowScope.Day(context: Context, cell: DayCell, pal: WidgetPalette, sp: Float, accent: Color, tight: Boolean) {
        // Height only: with a full size here the first day took the whole row and the other six vanished.
        Box(GlanceModifier.defaultWeight().fillMaxHeight().clickable(actionStartActivity(WidgetIntents.day(context, cell.date))), Alignment.Center) {
            val fill = dayFill(cell, accent)
            val txt = when {
                strongFill(cell) -> fixed(onDayColor(fill ?: accent))
                cell.isToday -> pal.onAccentP()
                cell.inMonth -> pal.textP()
                else -> pal.text2P()
            }
            val pill = GlanceModifier.cornerRadius(WidgetDims.d7).padding(horizontal = if (tight) Sizes.none else WidgetDims.d3)
            // Today: accent pill, or an accent ring around the colour the user gave it.
            val ring = if ((cell.isToday && fill != null) || (cell.flag && !cell.isToday)) GlanceModifier.cornerRadius(WidgetDims.d9).background(pal.accentP()).padding(if (tight) Sizes.hairline else WidgetDims.ring) else GlanceModifier
            Box(ring) {
                Box(if (fill != null) pill.background(fixed(fill)) else if (cell.isToday) pill.background(pal.accentP()) else pill, Alignment.Center) {
                    Text("${cell.date.dayOfMonth}", style = textStyle(txt, sp, 1f, if (cell.isToday || strongFill(cell)) FontWeight.Bold else FontWeight.Medium))
                }
            }
        }
    }

    private companion object { const val WIDE = 220f; const val SIDE_SHARE = 0.36f; const val TIGHT = 20f }
}
