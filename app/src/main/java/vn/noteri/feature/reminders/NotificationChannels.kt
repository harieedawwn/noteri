package vn.noteri.feature.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import vn.noteri.R

object NotificationChannels {
    const val REMINDERS = "reminders"
    const val CALENDAR = "calendar"
    const val UPDATES = "updates"

    /** Idempotent; called from App.onCreate. */
    fun create(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CALENDAR, context.getString(R.string.channel_calendar), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(UPDATES, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_LOW))
    }
}
