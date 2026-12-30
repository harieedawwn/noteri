package vn.noteri

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.data.settings.InkPrefs
import vn.noteri.core.data.settings.LibraryPrefs
import vn.noteri.core.data.today.CalendarRepository
import vn.noteri.core.data.today.TodayRepository
import vn.noteri.feature.audio.AudioLibrary
import vn.noteri.feature.audio.AudioRecorder
import vn.noteri.feature.backup.BackupController
import vn.noteri.feature.backup.BackupService
import vn.noteri.feature.pdf.PdfRepository
import vn.noteri.feature.reminders.AlarmManagerScheduler
import vn.noteri.feature.reminders.AlarmScheduler
import vn.noteri.feature.settings.AppSettings
import vn.noteri.feature.settings.backupMap
import vn.noteri.feature.settings.restoreMap
import vn.noteri.feature.update.UpdateController

/** Owns app-wide singletons (db, repositories, stores). Filled in by later phases; no DI framework. */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = AppSettings(context)
    val db by lazy { AppDatabase.open(context) }
    val docFiles = DocFiles(context.filesDir)
    val library by lazy { LibraryRepository(db, docFiles) }
    val alarms: AlarmScheduler by lazy { AlarmManagerScheduler(context, db, appScope, smartDefault = { settings.current().let { if (it.smartReminders) it.defaultReminderMin else null } }) }
    val today by lazy { TodayRepository(db, onTodosChanged = { alarms.rescheduleAll() }) }
    val calendar by lazy { CalendarRepository(context) }
    val libraryPrefs = LibraryPrefs(context)
    val pages = PageStore(docFiles)
    val links = vn.noteri.core.data.library.LinkIndex(docFiles)
    val inkPrefs = InkPrefs(context)
    val pdf by lazy { PdfRepository(context, db, docFiles) }
    val notes by lazy { vn.noteri.feature.notes.NoteStore(texts, library) }
    val texts by lazy { vn.noteri.feature.text.TextStore(db, docFiles, library) }
    /** A text file or text shared or opened from another app; the nav host imports it. */
    val incomingText = MutableStateFlow<vn.noteri.feature.text.IncomingText?>(null)
    val imageDocs by lazy { vn.noteri.feature.pdf.ImageDocs(db, docFiles, appScope) }
    /** A PDF shared or opened from another app; the import host consumes it. */
    val incomingPdf = MutableStateFlow<android.net.Uri?>(null)
    val updates = UpdateController(context, settings, appScope)
    val recorder by lazy { AudioRecorder(context, appScope) }
    val audio by lazy { AudioLibrary(context, library, docFiles) }
    val backupService by lazy {
        BackupService(
            db, docFiles, context.filesDir, context.cacheDir,
            appVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty(),
            settings = { settings.backupMap() + inkPrefs.backupMap() },
            applySettings = { settings.restoreMap(it); inkPrefs.restoreMap(it) },
            afterRestore = { alarms.rescheduleAll() },
        )
    }
    val backup by lazy { BackupController(context, backupService, appScope) }
    val recognizer: vn.noteri.feature.recognize.Recognizer by lazy { vn.noteri.feature.recognize.MlKitRecognizer() }
    val recognition by lazy {
        vn.noteri.feature.recognize.RecognizeController(
            context, settings, db, vn.noteri.feature.recognize.RecognitionIndexer(db, pages, library, recognizer), recognizer, appScope,
        )
    }
    val autoBackup by lazy { vn.noteri.feature.backup.auto.AutoBackup(context, settings, backupService) }
    val viewMemory by lazy { vn.noteri.feature.editor.canvas.ViewMemory(context) }
    val widgetStyles by lazy { vn.noteri.widget.WidgetStyleStore(context) }
    /** A `noteri://` link from a widget; the nav host consumes it. */
    val incomingLink = MutableStateFlow<android.net.Uri?>(null)
    /** A launcher shortcut that needs the library on screen ("record" opens the recorder); LibraryHome consumes it. */
    val pendingAction = MutableStateFlow<String?>(null)
}
