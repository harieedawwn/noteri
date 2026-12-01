package vn.noteri.feature.today

import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.cardType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val VI: Locale = Locale.forLanguageTag("vi-VN")

/** Cards grouped into grid rows: full-width cards sit alone, consecutive half-width cards pair up (a lone half goes full). */
fun layoutRows(cards: List<TodayCard>): List<List<TodayCard>> {
    val rows = ArrayList<List<TodayCard>>()
    var pending: TodayCard? = null
    for (c in cards) {
        val t = c.cardType() ?: continue
        if (t.fullWidth) {
            pending?.let { rows += listOf(it) }; pending = null
            rows += listOf(c)
        } else if (pending == null) pending = c
        else { rows += listOf(pending, c); pending = null }
    }
    pending?.let { rows += listOf(it) }
    return rows
}

/** Moves card [id] one step (−1 up, +1 down) in the flat order; no-op at the ends. */
fun moveCard(cards: List<TodayCard>, id: String, dir: Int): List<TodayCard> {
    val i = cards.indexOfFirst { it.id == id }
    val j = i + dir
    if (i < 0 || j !in cards.indices) return cards
    return cards.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
}

/** Moves card [id] by [steps] places (negative = up), clamped to the ends. */
fun moveCardBy(cards: List<TodayCard>, id: String, steps: Int): List<TodayCard> {
    val i = cards.indexOfFirst { it.id == id }
    if (i < 0 || steps == 0) return cards
    val j = (i + steps).coerceIn(0, cards.lastIndex)
    return cards.toMutableList().also { val c = it.removeAt(i); it.add(j, c) }
}

/** Types still addable: unique ones only when not already on the page. */
fun addableTypes(cards: List<TodayCard>): List<CardType> =
    CardType.entries.filter { t -> !t.unique || cards.none { it.type == t.name } }

/** To-dos listed for [day]: that day's, undated ones, and (for today) unfinished earlier ones. Open first. */
fun todosFor(all: List<Todo>, day: LocalDate, today: LocalDate): List<Todo> =
    all.filter { t ->
        val d = t.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        d == null || d == day || (day == today && d < today && !t.done)
    }.sortedWith(compareBy<Todo> { it.done }.thenBy { it.time ?: Int.MAX_VALUE }.thenBy { it.sort })

fun formatMinutes(m: Int) = "%02d:%02d".format(m / 60, m % 60)

private val DATE_LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", VI)
private val DATE_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d/M/yyyy", VI)
fun LocalDate.longVi(): String = format(DATE_LONG).replaceFirstChar { it.uppercase(VI) }
fun LocalDate.shortVi(): String = format(DATE_SHORT)

/** Weekday header letters, Monday first (T2 … CN). */
val WEEKDAYS = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

/** Column headers for a week that starts on Monday or Sunday. */
fun weekdayLabels(monday: Boolean): List<String> = if (monday) WEEKDAYS else listOf(WEEKDAYS.last()) + WEEKDAYS.dropLast(1)
