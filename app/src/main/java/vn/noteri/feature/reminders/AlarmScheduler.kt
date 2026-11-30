package vn.noteri.feature.reminders

/** Schedules reminders. P05 provides the real implementation (AlarmManager exact, inexact fallback). */
interface AlarmScheduler {
    /** Re-create every pending alarm from storage (after boot, time change, timezone change). */
    fun rescheduleAll()
}

/** No-op until P05. */
object NoAlarmScheduler : AlarmScheduler {
    override fun rescheduleAll() = Unit
}
