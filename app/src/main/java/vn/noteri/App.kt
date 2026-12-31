package vn.noteri

import android.app.Application
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.noteri.feature.reminders.NotificationChannels

private const val SCHEDULE_DELAY_MS = 3_000L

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
        registerActivityLifecycleCallbacks(vn.noteri.widget.AppVisible)
        NotificationChannels.create(this)
        // The "Tạo mới" renders are ready before its sheet can open.
        container.appScope.launch(vn.noteri.feature.library.thumbs.ThumbCache.decoders) { vn.noteri.feature.library.CreateIcons.load(this@App) }
        container.alarms.rescheduleAll()
        // Background schedules only need to exist, not to exist before the first frame.
        container.appScope.launch {
            delay(SCHEDULE_DELAY_MS)
            container.recognition.ensureScheduled()
            runCatching { vn.noteri.feature.update.UpdateWorker.schedule(this@App) }
            container.autoBackup.ensureScheduled()
        }
        vn.noteri.widget.WidgetUpdater(this, container, container.appScope).start()
    }
}
