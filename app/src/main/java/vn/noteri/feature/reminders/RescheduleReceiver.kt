package vn.noteri.feature.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED: re-schedule all alarms. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NoAlarmScheduler.rescheduleAll()
    }
}
