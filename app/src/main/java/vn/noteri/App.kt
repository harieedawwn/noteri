package vn.noteri

import android.app.Application
import kotlinx.coroutines.launch
import vn.noteri.feature.reminders.NotificationChannels

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Debug builds log main-thread disk/network access (P35 perf sanity); never crashes, never on in release.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build(),
            )
        }
        container = AppContainer(this)
        NotificationChannels.create(this)
        container.alarms.rescheduleAll()
        container.recognition.ensureScheduled()
        container.appScope.launch { container.autoBackup.ensureScheduled() }
        runCatching { vn.noteri.feature.update.UpdateWorker.schedule(this) }
        vn.noteri.widget.WidgetUpdater(this, container, container.appScope).start()
    }
}
