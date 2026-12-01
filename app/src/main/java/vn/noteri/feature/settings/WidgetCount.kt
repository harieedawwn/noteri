package vn.noteri.feature.settings

import android.appwidget.AppWidgetManager
import android.content.Context

/** Number of Noteri widgets currently placed on the home screen (0 when none or the launcher refuses). */
object WidgetCount {
    fun placed(context: Context): Int = runCatching {
        val m = AppWidgetManager.getInstance(context)
        m.getInstalledProvidersForPackage(context.packageName, null).sumOf { m.getAppWidgetIds(it.provider).size }
    }.getOrDefault(0)
}
