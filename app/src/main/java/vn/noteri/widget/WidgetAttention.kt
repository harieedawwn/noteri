package vn.noteri.widget

import vn.noteri.core.data.today.DayMark
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How strongly an important day is drawn: the closer it is, the more colour (docs/spec/v3/widgets-v2.md "Attention"). */
enum class Heat(val alpha: Float) { NONE(0f), SOFT(0.22f), MEDIUM(0.55f), FULL(1f) }

/** One line of the month widget's ticker. [days] = 0 for today; [time] is "H:mm" for a timed item of today; [date] is what a tap opens. */
data class TickerItem(val kind: Kind, val title: String, val days: Int, val time: String? = null, val date: LocalDate? = null) {
    enum class Kind { IMPORTANT, TODAY_ITEM }
}

object WidgetAttention {
    /** Last day (inclusive) that still gets the full colour, ring and pulse. */
    const val FULL_DAYS = 3
    const val MEDIUM_DAYS = 7
    /** Beyond this the tint is dropped: a day two months away should not shout. */
    const val SOFT_DAYS = 60
    const val MAX_TICKER = 3

    /** Heat for an important day [daysAway] from today (negative = past → none). */
    fun heat(daysAway: Int): Heat = when {
        daysAway < 0 -> Heat.NONE
        daysAway <= FULL_DAYS -> Heat.FULL
        daysAway <= MEDIUM_DAYS -> Heat.MEDIUM
        daysAway <= SOFT_DAYS -> Heat.SOFT
        else -> Heat.NONE
    }

    fun heatOf(mark: DayMark?, date: LocalDate, today: LocalDate): Heat =
        if (mark?.important == true) heat(ChronoUnit.DAYS.between(today, date).toInt()) else Heat.NONE

    /** The flag marks an important day on the day itself (attention on). */
    fun flagged(mark: DayMark?, date: LocalDate, today: LocalDate) = mark?.important == true && date == today

    /** Ring + pulse apply to important days that are today or at most [FULL_DAYS] away. */
    fun pulses(heat: Heat) = heat == Heat.FULL

    /**
     * Ticker order: important days nearest first (today pinned on top), then today's timed items by time.
     * At most [MAX_TICKER] lines; when [attention] is off only today's items are shown.
     * On an important day itself the ticker is pinned: only today's important day(s) are shown, so it stops rotating away.
     */
    fun ticker(today: LocalDate, marks: Collection<DayMark>, todayLines: List<AgendaLine>, attention: Boolean = true): List<TickerItem> {
        val important = if (!attention) emptyList() else marks.filter { it.important }
            .mapNotNull { m -> runCatching { LocalDate.parse(m.date) }.getOrNull()?.let { m to ChronoUnit.DAYS.between(today, it).toInt() } }
            .filter { it.second in 0..SOFT_DAYS }.sortedBy { it.second }
            .map { (m, d) -> TickerItem(TickerItem.Kind.IMPORTANT, m.note?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "", d, date = today.plusDays(d.toLong())) }
        val pinned = important.filter { it.days == 0 }
        if (pinned.isNotEmpty()) return pinned.take(MAX_TICKER)
        val items = todayLines.filter { !it.done && it.time != null }.sortedBy { minutes(it.time) }
            .map { TickerItem(TickerItem.Kind.TODAY_ITEM, it.text, 0, it.time, today) }
        return (important + items).take(MAX_TICKER)
    }

    private fun minutes(t: String?): Int = t?.split(':')?.let { (it.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) } ?: Int.MAX_VALUE
}
