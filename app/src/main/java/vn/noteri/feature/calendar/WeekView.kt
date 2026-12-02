package vn.noteri.feature.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import vn.noteri.R
import vn.noteri.core.data.today.weekOf
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.today.longVi
import vn.noteri.feature.today.weekdayLabels
import java.time.LocalDate

/** First hour visible when the timeline opens (the screen shows about 07–21, the rest scrolls). */
const val FIRST_HOUR = 7

/** Tuần: 7 day columns, an all-day row, hours with event blocks and a now line. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekView(ctx: CalCtx, anchor: LocalDate, actions: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val days = remember(anchor, ctx.monday) { weekOf(anchor, ctx.monday) }
    val labels = weekdayLabels(ctx.monday)
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(CalendarDims.hourGutter))
            days.forEachIndexed { i, d ->
                val mark = ctx.markOn(d)
                val fill = mark.fill()
                Column(
                    Modifier.weight(1f).combinedClickable(onClick = { actions.onSelect(d) }, onLongClick = { actions.onOpenDay(d) })
                        .semantics { contentDescription = d.longVi() }.padding(vertical = Space.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(labels[i], style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
                    Box(
                        Modifier.size(CalendarDims.todayCircle + Space.xs).background(if (d == ctx.today) c.accent else fill ?: androidx.compose.ui.graphics.Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(d.dayOfMonth.toString(), style = NoteriTheme.type.label, maxLines = 1, color = when { d == ctx.today -> c.onAccent; fill != null -> onDayColor(fill); else -> c.ink })
                    }
                }
            }
        }
        AllDayRow(ctx, days)
        val px = with(LocalDensity.current) { (CalendarDims.hourHeight * FIRST_HOUR).roundToPx() }
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(px))) {
            HourGrid()
            Row(Modifier.fillMaxWidth().height(TimelineHeight)) {
                Spacer(Modifier.width(CalendarDims.hourGutter))
                days.forEach { d -> DayBlocks(ctx, d, compact = true, onEvent = actions.onOpenEvent, modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AllDayRow(ctx: CalCtx, days: List<LocalDate>) {
    val c = NoteriTheme.colors
    val perDay = remember(ctx, days) {
        days.map { d -> ctx.chipsOn(d).filter { !(it.kind == ChipKind.EVENT && it.time != null) } }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = CalendarDims.allDayRowMin).padding(vertical = CalendarDims.cellGap)) {
        Box(Modifier.width(CalendarDims.hourGutter).padding(end = Space.xs), contentAlignment = Alignment.TopEnd) {
            Text(stringResource(R.string.cal_week_all_day), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText), color = c.ink2, textAlign = TextAlign.End, maxLines = 2)
        }
        perDay.forEach { chips ->
            Column(Modifier.weight(1f).padding(horizontal = CalendarDims.cellGap)) {
                val n = visibleChipCount(chips.size, MAX_ALL_DAY)
                chips.take(n).forEach { ChipLine(it, Modifier.padding(bottom = CalendarDims.cellGap)) }
                if (chips.size > n) Text(stringResource(R.string.cal_more, chips.size - n), style = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText), color = c.ink2)
            }
        }
    }
}

private const val MAX_ALL_DAY = 3
