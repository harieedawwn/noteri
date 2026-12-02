package vn.noteri.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Cleans a widget's saved style and cached bitmaps when the user removes it. */
abstract class NoteriWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val store = context.container.widgetStyles
        CoroutineScope(Dispatchers.IO).launch { appWidgetIds.forEach { store.delete(it); PageBitmaps.clear(context, it) } }
    }
}

class PageWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = PageWidget() }
class StickyWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = StickyWidget() }
class MonthWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MonthWidget() }
class WeekWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = WeekWidget() }
class AgendaWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = AgendaWidget() }
class CountdownWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CountdownWidget() }
class FolderWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = FolderWidget() }
class MiniWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MiniCalendarWidget() }
class TimetableWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TimetableWidget() }
class QuickWidgetReceiver : NoteriWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = QuickNoteWidget() }

/** Date change, clock change and time-zone change: calendar widgets move to the new day. */
class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { WidgetRegistry.updateAll(context) } finally { pending.finish() } }
    }
}
