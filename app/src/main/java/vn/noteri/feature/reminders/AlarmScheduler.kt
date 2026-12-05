package vn.noteri.feature.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import vn.noteri.core.data.db.AppDatabase
import java.time.ZoneId

/** Schedules reminders. */
interface AlarmScheduler {
    /** Re-create every pending alarm from storage (after boot, time change, timezone change, any to-do edit). */
    fun rescheduleAll() = rescheduleAll {}

    /** Same, and calls [done] when the alarms are set (on a background thread). */
    fun rescheduleAll(done: () -> Unit)
}

/** Used by tests and previews. */
object NoAlarmScheduler : AlarmScheduler {
    override fun rescheduleAll(done: () -> Unit) = done()
}

/** AlarmManager exact alarms; falls back to inexact when exact alarms are not permitted. One alarm per to-do id. */
class AlarmManagerScheduler(
    private val context: Context, private val db: AppDatabase, private val scope: CoroutineScope,
    /** Lead time for to-dos that have a time but no reminder; null = smart reminders are off. */
    private val smartDefault: suspend () -> Int? = { null },
) : AlarmScheduler {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val planned = HashSet<Long>()
    /** rescheduleAll runs on IO and can be called twice at once; the plan sets are only touched under this lock. */
    private val planLock = kotlinx.coroutines.sync.Mutex()
    private val snoozes = context.getSharedPreferences("reminder_snoozes", Context.MODE_PRIVATE)

    override fun rescheduleAll(done: () -> Unit) {
        scope.launch(kotlinx.coroutines.Dispatchers.IO) { try { planLock.withLock {
            val todos = db.todos().all()
            val now = System.currentTimeMillis()
            val smart = smartDefault()
            val pending = ReminderMath.withSnoozes(ReminderMath.pending(todos, now, ZoneId.systemDefault(), smart), todos, snoozeMap(), now)
            pruneSnoozes(pending.map { it.first.id }.toSet())
            val keep = pending.map { it.first.id }.toSet()
            for (id in planned - keep) cancel(id)
            planned.clear(); planned.addAll(keep)
            // Also cancel alarms of to-dos that no longer qualify (done / deleted / edited), e.g. after a process restart.
            todos.filter { it.id !in keep }.forEach { cancel(it.id) }
            pending.forEach { (t, at) -> schedule(t.id, at) }
            planImportant(now, smart != null)
        } } finally { done() } }
    }

    private var plannedImportant = HashSet<ImportantAlarm>()

    /** 7:00 reminders for important days (3 days before and the day itself); the receiver re-checks the day when it fires. */
    private suspend fun planImportant(now: Long, on: Boolean) {
        val wanted = if (on) ImportantDays.pending(db.dayMarks().important(), now, ZoneId.systemDefault()) else emptyList()
        val keep = wanted.map { it.first }.toSet()
        for (a in plannedImportant - keep) alarms.cancel(importantIntent(a))
        plannedImportant = HashSet(keep)
        for ((a, at) in wanted) {
            val exact = android.os.Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
            val pi = importantIntent(a)
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun importantIntent(a: ImportantAlarm): PendingIntent =
        PendingIntent.getBroadcast(context, ImportantDays.requestCode(a), ReminderReceiver.important(context, a), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun schedule(id: Long, at: Long) {
        val pi = intent(id)
        val exact = android.os.Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun cancel(id: Long) = alarms.cancel(intent(id))

    /** Snooze: remembered on disk so a reboot before it fires does not lose it. */
    fun snooze(id: Long, at: Long) {
        snoozes.edit().putLong(id.toString(), at).apply()
        schedule(id, at)
    }

    private fun snoozeMap(): Map<Long, Long> = snoozes.all.mapNotNull { (k, v) -> k.toLongOrNull()?.let { id -> (v as? Long)?.let { id to it } } }.toMap()

    private fun pruneSnoozes(live: Set<Long>) {
        val stale = snoozeMap().keys.filter { it !in live }
        if (stale.isNotEmpty()) snoozes.edit().apply { stale.forEach { remove(it.toString()) } }.apply()
    }

    private fun intent(id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context, id.toInt(), ReminderReceiver.fire(context, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
