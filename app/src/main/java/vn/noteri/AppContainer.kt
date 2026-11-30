package vn.noteri

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import vn.noteri.feature.settings.AppSettings
import vn.noteri.feature.update.UpdateController

/** Owns app-wide singletons (db, repositories, stores). Filled in by later phases; no DI framework. */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = AppSettings(context)
    val updates = UpdateController(context, settings, appScope)
}
