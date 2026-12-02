package vn.noteri.feature.calendar

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.Todo
import vn.noteri.core.design.DayColors
import java.time.LocalDate
import java.time.ZoneId

/** Everything the four views read, bundled so each view takes one parameter. */
@Immutable
class CalCtx(
    val today: LocalDate,
    val monday: Boolean,
    val marks: Map<String, DayMark>,
    val events: Map<LocalDate, List<AgendaItem>>,
    todos: List<Todo>,
    val timetable: List<TimetableSlot>,
    val zone: ZoneId = ZoneId.systemDefault(),
) {
    val allTodos: List<Todo> = todos
    private val dated: Map<String?, List<Todo>> = todos.groupBy { it.date }
    fun tasksOn(d: LocalDate): List<Todo> = dated[d.toString()].orEmpty()
    fun eventsOn(d: LocalDate): List<AgendaItem> = events[d].orEmpty()
    fun markOn(d: LocalDate): DayMark? = marks[d.toString()]
    fun chipsOn(d: LocalDate): List<DayChip> = dayChips(eventsOn(d), tasksOn(d), markOn(d), zone)
}

/** Colour of a day mark (null when the day has none). */
fun DayMark?.fill(): Color? = this?.color?.let { DayColors.all.getOrNull(it) }

/** Actions the views raise; the screen decides what they do. */
class CalActions(
    val onSelect: (LocalDate) -> Unit,
    val onOpenDay: (LocalDate) -> Unit,
    val onOpenEvent: (Long) -> Unit,
    val onToggleTask: (Todo) -> Unit,
)
