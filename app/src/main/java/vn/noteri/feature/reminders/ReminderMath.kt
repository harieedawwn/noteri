package vn.noteri.feature.reminders

import vn.noteri.core.data.today.Todo
import java.time.LocalDate
import java.time.ZoneId

/** Pure scheduling math for to-do reminders. */
object ReminderMath {
    const val SNOOZE_MINUTES = 10

    /** Epoch millis when [t] should notify, or null when it has no date/time/reminder or is done. */
    fun triggerAt(t: Todo, zone: ZoneId, defaultMin: Int? = null): Long? {
        val date = t.date ?: return null
        val time = t.time ?: return null
        // Smart reminders (P25): a to-do with a time but no reminder gets the default lead time.
        val offset = t.reminderMinutes ?: defaultMin ?: return null
        if (t.done) return null
        val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        return day.atStartOfDay(zone).plusMinutes((time - offset).toLong()).toInstant().toEpochMilli()
    }

    /** Alarms still in the future, soonest first. */
    fun pending(todos: List<Todo>, now: Long, zone: ZoneId, defaultMin: Int? = null): List<Pair<Todo, Long>> =
        todos.mapNotNull { t -> triggerAt(t, zone, defaultMin)?.takeIf { it > now }?.let { t to it } }.sortedBy { it.second }

    /** [pending] plus still-future snoozes of unfinished to-dos (a snooze replaces that to-do's own alarm), soonest first. */
    fun withSnoozes(pending: List<Pair<Todo, Long>>, todos: List<Todo>, snoozes: Map<Long, Long>, now: Long): List<Pair<Todo, Long>> {
        val byId = todos.associateBy { it.id }
        val snoozed = snoozes.mapNotNull { (id, at) -> byId[id]?.takeIf { !it.done && at > now }?.let { it to at } }
        val ids = snoozed.map { it.first.id }.toSet()
        return (pending.filter { it.first.id !in ids } + snoozed).sortedBy { it.second }
    }

    fun snoozeAt(now: Long) = now + SNOOZE_MINUTES * 60_000L
}
