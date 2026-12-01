package vn.noteri.feature.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.weekOf
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.onDayColor
import java.time.LocalDate

const val WEEK_PAGES = 1040
const val WEEK_CENTER = WEEK_PAGES / 2

fun weekPageStart(page: Int, today: LocalDate, monday: Boolean = true): LocalDate = weekOf(today, monday).first().plusWeeks((page - WEEK_CENTER).toLong())

/** Seven days; today is filled with the accent, coloured days show their colour, the selected day gets a ring. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekStrip(
    state: PagerState, today: LocalDate, selected: LocalDate, marks: Map<String, DayMark>, hasTodo: (LocalDate) -> Boolean,
    onSelect: (LocalDate) -> Unit, onLongPress: (LocalDate) -> Unit, modifier: Modifier = Modifier, weekStartsMonday: Boolean = true,
) {
    val labels = weekdayLabels(weekStartsMonday)
    HorizontalPager(state, modifier.fillMaxWidth(), key = { it }) { page ->
        val start = weekPageStart(page, today, weekStartsMonday)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (i in 0 until 7) {
                val d = start.plusDays(i.toLong())
                DayCell(d, labels[i], d == today, d == selected, marks[d.toString()], hasTodo(d), { onSelect(d) }, { onLongPress(d) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate, label: String, isToday: Boolean, isSelected: Boolean, mark: DayMark?, dot: Boolean,
    onClick: () -> Unit, onLong: () -> Unit, modifier: Modifier,
) {
    val c = NoteriTheme.colors
    val fill: Color? = mark?.color?.let { DayColors.all.getOrNull(it) } ?: if (isToday) c.accent else null
    val textColor = when {
        fill == null -> c.ink
        mark?.color != null -> onDayColor(fill)
        else -> c.onAccent
    }
    val cd = "${day.longVi()}${if (mark?.note != null) ", ${mark.note}" else ""}"
    Column(
        modifier.pressScale(onClick, onLong).semantics { contentDescription = cd; selected = isSelected }.padding(vertical = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
        Box(
            Modifier.padding(top = Space.xs).size(Sizes.dayCircle).background(fill ?: Color.Transparent, CircleShape)
                .then(if (isSelected) Modifier.border(Sizes.ringBold, c.accent, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Text(day.dayOfMonth.toString(), style = NoteriTheme.type.body, color = textColor, maxLines = 1) }
        Box(Modifier.padding(top = Space.xs).size(Sizes.dayDot).background(if (dot || mark?.note != null) c.ink2 else Color.Transparent, CircleShape))
    }
}
