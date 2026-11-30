package vn.noteri

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.data.settings.InkPrefs
import vn.noteri.core.data.settings.LibraryPrefs
import vn.noteri.core.data.today.CalendarRepository
import vn.noteri.core.data.today.TodayRepository
import vn.noteri.feature.reminders.AlarmManagerScheduler
import vn.noteri.feature.reminders.AlarmScheduler
import vn.noteri.feature.settings.AppSettings
import vn.noteri.feature.update.UpdateController

/** Owns app-wide singletons (db, repositories, stores). Filled in by later phases; no DI framework. */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = AppSettings(context)
    val db by lazy { AppDatabase.open(context) }
    val docFiles = DocFiles(context.filesDir)
    val library by lazy { LibraryRepository(db, docFiles) }
    val alarms: AlarmScheduler by lazy { AlarmManagerScheduler(context, db, appScope) }
    val today by lazy { TodayRepository(db, onTodosChanged = { alarms.rescheduleAll() }) }
    val calendar by lazy { CalendarRepository(context) }
    val libraryPrefs = LibraryPrefs(context)
    val pages = PageStore(docFiles)
    val inkPrefs = InkPrefs(context)
    val updates = UpdateController(context, settings, appScope)
}
