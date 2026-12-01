package vn.noteri.widget

import android.appwidget.AppWidgetManager
import android.content.Context

object WidgetSizes {
    /** Largest size (dp) the launcher gave this widget in either orientation; 110×110 when it reports nothing. */
    fun of(context: Context, widgetId: Int): Pair<Int, Int> {
        val o = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
        val w = maxOf(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0))
        val h = maxOf(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0))
        return (if (w > 0) w else 110) to (if (h > 0) h else 110)
    }
}
