package vn.noteri.feature.reminders

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.MainActivity
import vn.noteri.R

/** Alarm fired → notification with "Xong" / "Nhắc lại 10 phút"; the two actions come back here. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_IMPORTANT) { onImportant(context, intent); return }
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id < 0) return
        val container = (context.applicationContext as? App)?.container ?: return
        val nm = context.getSystemService(NotificationManager::class.java)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val todo = container.db.todos().get(id)
                when (intent.action) {
                    ACTION_FIRE -> if (todo != null && !todo.done) nm.notify(id.toInt(), build(context, id, todo.text, todo.time))
                    ACTION_DONE -> { nm.cancel(id.toInt()); container.today.setDone(id, true) }
                    ACTION_SNOOZE -> {
                        nm.cancel(id.toInt())
                        (container.alarms as? AlarmManagerScheduler)?.snooze(id, ReminderMath.snoozeAt(System.currentTimeMillis()))
                    }
                }
            } finally { pending.finish() }
        }
    }

    private fun onImportant(context: Context, intent: Intent) {
        val container = (context.applicationContext as? App)?.container ?: return
        val date = intent.getStringExtra(EXTRA_DATE) ?: return
        val before = intent.getIntExtra(EXTRA_BEFORE, 0)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val mark = container.db.dayMarks().get(date)?.takeIf { it.important } ?: return@launch
                if (!container.settings.current().smartReminders) return@launch
                val note = mark.note?.takeIf { it.isNotBlank() } ?: context.getString(R.string.important_default_note)
                val text = if (before == 0) context.getString(R.string.important_today, note) else context.getString(R.string.important_in_days, before, note)
                val n = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome).setContentTitle(text)
                    .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
                context.getSystemService(NotificationManager::class.java).notify(ImportantDays.requestCode(ImportantAlarm(java.time.LocalDate.parse(date), before)), n)
            } finally { pending.finish() }
        }
    }

    private fun build(c: Context, id: Long, text: String, time: Int?) =
        NotificationCompat.Builder(c, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(text)
            .setContentText(time?.let { c.getString(R.string.reminder_at, "%02d:%02d".format(it / 60, it % 60)) })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(0, c.getString(R.string.reminder_done), action(c, ACTION_DONE, id))
            .addAction(0, c.getString(R.string.reminder_snooze), action(c, ACTION_SNOOZE, id))
            .build()

    private fun action(c: Context, a: String, id: Long) =
        PendingIntent.getBroadcast(c, id.toInt() * 3 + if (a == ACTION_DONE) 1 else 2, intent(c, a, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val ACTION_FIRE = "vn.noteri.reminder.FIRE"
        const val ACTION_DONE = "vn.noteri.reminder.DONE"
        const val ACTION_SNOOZE = "vn.noteri.reminder.SNOOZE"
        const val ACTION_IMPORTANT = "vn.noteri.reminder.IMPORTANT"
        const val EXTRA_ID = "todoId"
        const val EXTRA_DATE = "date"
        const val EXTRA_BEFORE = "before"
        fun important(c: Context, a: ImportantAlarm) = Intent(c, ReminderReceiver::class.java).setAction(ACTION_IMPORTANT)
            .putExtra(EXTRA_DATE, a.date.toString()).putExtra(EXTRA_BEFORE, a.daysBefore)
        fun intent(c: Context, a: String, id: Long) = Intent(c, ReminderReceiver::class.java).setAction(a).putExtra(EXTRA_ID, id)
        fun fire(c: Context, id: Long) = intent(c, ACTION_FIRE, id)
    }
}
