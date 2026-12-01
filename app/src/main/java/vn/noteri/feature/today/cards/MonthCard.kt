package vn.noteri.feature.today.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.onDayColor
import vn.noteri.feature.today.CardFrame
import vn.noteri.feature.today.VI
import vn.noteri.feature.today.weekdayLabels
import java.time.LocalDate
import java.time.YearMonth

/** Month grid of the selected day's month: day colours, one-line labels (day note, else the first to-do). */
@Composable
fun MonthCard(env: CardEnv) {
    val c = NoteriTheme.colors
    val selected by env.vm.selected.collectAsState()
    val marks by env.vm.marks.collectAsState()
    val todos by env.vm.todos.collectAsState()
    val monday by env.vm.weekMonday.collectAsState()
    val month = YearMonth.from(selected)
    val grid = remember(month, monday) { monthGrid(month, monday) }
    val byDay = remember(todos) { todos.filter { it.date != null }.groupBy { it.date!! } }
    val title = month.atDay(1).format(java.time.format.DateTimeFormatter.ofPattern("'Tháng' M, yyyy", VI))
    CardFrame(title) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                weekdayLabels(monday).forEach { Text(it, style = NoteriTheme.type.caption, color = c.ink2, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
            grid.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(top = Space.xs)) {
                    week.forEach { d ->
                        val key = d.toString()
                        val label = marks[key]?.note ?: byDay[key]?.firstOrNull { !it.done }?.text ?: byDay[key]?.firstOrNull()?.text
                        val struck = marks[key]?.note == null && byDay[key]?.all { it.done } == true
                        Cell(d, d.month == month.month, d == selected, d == env.vm.today, marks[key]?.color, label, struck, { env.vm.select(d) }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(d: LocalDate, inMonth: Boolean, isSel: Boolean, isToday: Boolean, color: Int?, label: String?, struck: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = NoteriTheme.colors
    val fill = color?.let { DayColors.all.getOrNull(it) } ?: if (isToday) c.accent else null
    val text = when { fill == null -> if (inMonth) c.ink else c.ink2; color != null -> onDayColor(fill!!); else -> c.onAccent }
    Column(modifier.padding(horizontal = Sizes.hairline).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.height(Sizes.monthCell).fillMaxWidth().then(if (fill != null) Modifier.background(fill, Shapes.field) else Modifier)
                .then(if (isSel) Modifier.border(Sizes.ring, c.accent, Shapes.field) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Text(d.dayOfMonth.toString(), style = NoteriTheme.type.label, color = text, maxLines = 1) }
        Text(
            label.orEmpty().ifEmpty { " " }, style = NoteriTheme.type.caption.copy(fontSize = LABEL_SP.sp, lineHeight = LABEL_SP.sp),
            color = c.ink2, maxLines = 1, overflow = TextOverflow.Clip, textDecoration = if (struck) TextDecoration.LineThrough else null,
        )
    }
}

private const val LABEL_SP = 9
