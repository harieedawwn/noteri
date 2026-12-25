package vn.noteri.feature.calendar.drag

import androidx.compose.runtime.Immutable
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.firstDate
import vn.noteri.feature.today.WEEKDAYS
import vn.noteri.feature.today.formatMinutes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

const val STEP_MIN = 15
const val DAY_MIN = 24 * 60
/** How tall a timed to-do is drawn: it has a start but no length. */
const val TODO_MIN = 30
const val DRAFT_MIN = 60
private const val MS_PER_MIN = 60_000L
private const val MS_PER_DAY = 86_400_000L

/** Something that can be picked up. [day] is the day it was grabbed on, [start] its start in minutes of that day (null = no time). */
sealed interface DragItem {
    val key: String
    val title: String
    val day: LocalDate
    val start: Int?
    val duration: Int

    @Immutable data class OfEvent(val event: AgendaItem, override val day: LocalDate, val zone: ZoneId) : DragItem {
        override val key get() = eventKey(event)
        override val title get() = event.title
        override val start: Int? = if (event.allDay) null else
            ((event.begin - day.atStartOfDay(zone).toInstant().toEpochMilli()) / MS_PER_MIN).toInt()
        override val duration: Int = ((event.end - event.begin) / MS_PER_MIN).toInt()
    }

    @Immutable data class OfTodo(val todo: Todo, override val day: LocalDate) : DragItem {
        override val key get() = todoKey(todo)
        override val title get() = todo.text.lineSequence().first()
        override val start get() = todo.time
        override val duration get() = TODO_MIN
    }
}

fun eventKey(e: AgendaItem) = "e${e.eventId}-${e.begin}"
fun todoKey(t: Todo) = "t${t.id}"

/** Why an item stays where it is. */
enum class Refusal { RECURRING, READ_ONLY }

fun DragItem.refusal(canWrite: Boolean): Refusal? = when (this) {
    is DragItem.OfTodo -> null
    is DragItem.OfEvent -> if (event.recurring) Refusal.RECURRING else if (!event.writable || !canWrite) Refusal.READ_ONLY else null
}

/** Where the held item would land. [start] = minutes of [day], null = no time (all-day row, or an item without one). */
@Immutable data class Landing(val day: LocalDate, val start: Int?)

/**
 * Start minute for a block whose top edge is at [raw]: the original start while it is still closest, else the next 15-minute
 * step, kept inside the day so the block never crosses midnight.
 */
fun dropStart(raw: Float, original: Int?, duration: Int): Int {
    if (original != null && abs(raw - original) < STEP_MIN / 2f) return original
    val room = if (duration < DAY_MIN) DAY_MIN - maxOf(duration, STEP_MIN) else DAY_MIN - STEP_MIN
    return ((raw / STEP_MIN).roundToInt() * STEP_MIN).coerceIn(0, room / STEP_MIN * STEP_MIN)
}

/** End minute of a new event being stretched down to [raw]: at least one step long, at most until midnight. */
fun draftEnd(start: Int, raw: Float): Int = ((raw / STEP_MIN).roundToInt() * STEP_MIN).coerceIn(start + STEP_MIN, DAY_MIN)

/** Start of a new event under the finger: the step the finger is in, early enough for [DRAFT_MIN] to fit. */
fun draftStart(raw: Float): Int = ((raw / STEP_MIN).toInt() * STEP_MIN).coerceIn(0, DAY_MIN - DRAFT_MIN)

/** [item]'s event after landing on [to]; the length stays, all-day events only change day. Same instance = nothing moved. */
fun moved(item: DragItem.OfEvent, to: Landing): AgendaItem {
    val e = item.event
    val days = ChronoUnit.DAYS.between(item.day, to.day)
    if (e.allDay) return if (days == 0L) e else e.copy(begin = e.begin + days * MS_PER_DAY, end = e.end + days * MS_PER_DAY)
    val keepsTime = to.start == null || to.start == item.start
    if (days == 0L && keepsTime) return e
    val local = if (keepsTime) Instant.ofEpochMilli(e.begin).atZone(item.zone).toLocalDateTime().plusDays(days)
    else to.day.atStartOfDay().plusMinutes(to.start!!.toLong())
    val begin = local.atZone(item.zone).toInstant().toEpochMilli()
    return e.copy(begin = begin, end = begin + (e.end - e.begin))
}

/** [t] after landing on [to]; losing its time also drops the reminder that depended on it. */
fun moved(t: Todo, to: Landing): Todo {
    val date = to.day.toString()
    return if (t.date == date && t.time == to.start) t else t.copy(date = date, time = to.start, reminderMinutes = t.reminderMinutes.takeIf { to.start != null })
}

/** "T5 14/12" or "T5 14/12, 14:15 – 15:15" (a to-do has no end). */
fun landingLabel(l: Landing, end: Int?): String {
    val day = "${WEEKDAYS[l.day.dayOfWeek.value - 1]} ${l.day.dayOfMonth}/${l.day.monthValue}"
    val start = l.start ?: return day
    return "$day, ${clock(start)}" + if (end != null) " – ${clock(end)}" else ""
}

private fun clock(min: Int) = formatMinutes(Math.floorMod(min, DAY_MIN))

/** The day a moved event starts on, for the "đã chuyển" message. */
fun AgendaItem.landing(zone: ZoneId): Landing = Landing(
    firstDate(zone), if (allDay) null else Instant.ofEpochMilli(begin).atZone(zone).let { it.hour * 60 + it.minute },
)
