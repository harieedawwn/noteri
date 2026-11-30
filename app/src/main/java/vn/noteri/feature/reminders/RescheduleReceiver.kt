package vn.noteri.feature.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import vn.noteri.App

/** BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED: re-schedule all alarms. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as? App)?.container?.alarms?.rescheduleAll()
    }
}
