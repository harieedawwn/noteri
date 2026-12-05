package vn.noteri.feature.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import vn.noteri.App

/**
 * BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED / exact-alarm permission change / app update: re-schedule all alarms.
 * [goAsync] keeps the process alive until the reschedule has finished.
 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarms = (context.applicationContext as? App)?.container?.alarms ?: return
        val pending = goAsync()
        alarms.rescheduleAll { pending.finish() }
    }
}
