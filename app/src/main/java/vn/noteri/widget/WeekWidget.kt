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
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.calendar.weekNumber

/** "Tuần": seven columns, each on the colour the user gave the day, with its events in small text that wraps instead of being cut. */
class WeekWidget : NoteriWidget<List<DayCell>>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): List<DayCell> {
        val today = LocalDate.now()
        val snap = WidgetData.calendar(context.container, WidgetGrid.week(today, today, emptyMap(), emptyMap(), style.mondayFirst).map { it.date })
        return WidgetGrid.week(today, today, snap.marks, snap.labels, style.mondayFirst, style.attention, MAX_LABELS)
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: List<DayCell>) {
        val size = LocalSize.current; val s = style.textScale
        val title = size.h >= TITLE_MIN
        val free = size.h - PAD * 2 - (if (title) TITLE_DP else 0f) - HEAD_DP
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(PAD.dp)) {
                if (title) Row(GlanceModifier.fillMaxWidth().height(TITLE_DP.dp).padding(horizontal = WidgetDims.d6), verticalAlignment = Alignment.CenterVertically) {
                    Text(CalendarText.monthTitle(YearMonth.from(d.first().date)), GlanceModifier.defaultWeight(), bold(pal.textP(), WidgetType.TITLE, s), maxLines = 1)
                    Text(context.getString(R.string.widget_week_no, weekNumber(d.first().date, style.mondayFirst)), style = textStyle(pal.text2P(), WidgetType.SMALL, s), maxLines = 1)
                }
                // Seven children only: a Glance row drops everything after the tenth, and dividers between days used to push Saturday and Sunday out.
                Row(GlanceModifier.fillMaxWidth().defaultWeight()) { for (cell in d) Day(context, cell, pal, s, free, pal.accentNow(context)) }
            }
        }
    }

    @Composable
    private fun RowScope.Day(context: Context, cell: DayCell, pal: WidgetPalette, s: Float, free: Float, accent: Color) {
        val fill = dayFill(cell, accent); val strong = strongFill(cell)
        val on = fixed(onDayColor(fill ?: accent))
        Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = Sizes.hairline).clickable(actionStartActivity(WidgetIntents.day(context, cell.date)))) {
            val ring = if (cell.isToday) GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d10).background(pal.accentP()).padding(WidgetDims.ring) else GlanceModifier.fillMaxSize()
            Box(ring) {
                val tile = GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d9)
                Column(if (fill != null) tile.background(fixed(fill)) else if (cell.isToday) tile.background(pal.bgP()) else tile, horizontalAlignment = Alignment.CenterHorizontally) {
                    val name = if (strong) on else if (cell.isToday) pal.accentP() else pal.text2P()
                    Text(CalendarText.weekday(cell.date.dayOfWeek), GlanceModifier.padding(top = WidgetDims.d2), textStyle(name, WidgetType.MICRO, 1f, FontWeight.Medium), maxLines = 1)
                    Text("${cell.date.dayOfMonth}", style = bold(if (strong) on else pal.textP(), NUMBER_SP, 1f), maxLines = 1)
                    Labels(context, cell.labels, if (strong) on else pal.textP(), if (strong) on else pal.text2P(), s, free)
                }
            }
        }
    }

    @Composable
    private fun Labels(context: Context, labels: List<String>, ink: ColorProvider, soft: ColorProvider, s: Float, free: Float) {
        val each = rowDp(WidgetType.MICRO, s)
        val lines = fitRows(free, each, 14)
        if (labels.isEmpty() || lines == 0) return
        // Share the rows: every event gets one, spare rows let the first ones wrap.
        val shown = if (labels.size > lines) (lines - 1).coerceAtLeast(0) else labels.size
        val spare = lines - shown - (if (labels.size > shown) 1 else 0)
        labels.take(shown).take(MAX_LABELS).forEachIndexed { i, l ->
            val wrap = 1 + if (shown == 0) 0 else spare / shown + if (i < spare % shown) 1 else 0
            Text(l, GlanceModifier.fillMaxWidth().padding(horizontal = WidgetDims.d3), textStyle(ink, WidgetType.MICRO, s).copy(textAlign = TextAlign.Center), maxLines = wrap.coerceAtMost(4))
        }
        if (labels.size > shown) Text(context.getString(R.string.widget_more_events, labels.size - shown), style = textStyle(soft, WidgetType.MICRO, s, FontWeight.Medium), maxLines = 1)
    }

    private companion object {
        const val MAX_LABELS = 7
        const val TITLE_MIN = 200f
        const val TITLE_DP = 22f
        const val HEAD_DP = 34f
        const val PAD = 5f
        const val NUMBER_SP = 13f
    }
}
