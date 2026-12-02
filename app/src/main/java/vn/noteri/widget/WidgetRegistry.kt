package vn.noteri.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.updateAll
import vn.noteri.R

/** What the config screen asks the user to pick for a widget. */
enum class Pick { PAGE, NOTE, FOLDER, COUNTDOWN, NONE }

/** One entry per widget type: the Glance widget, its receiver, and which options its config screen shows. */
enum class WidgetKind(val titleRes: Int, val receiver: Class<*>, val pick: Pick, val calendar: Boolean, val zoomable: Boolean, val make: () -> GlanceAppWidget) {
    PAGE(R.string.widget_page, PageWidgetReceiver::class.java, Pick.PAGE, false, true, { PageWidget() }),
    STICKY(R.string.widget_sticky, StickyWidgetReceiver::class.java, Pick.NOTE, false, true, { StickyWidget() }),
    MONTH(R.string.widget_month, MonthWidgetReceiver::class.java, Pick.NONE, true, false, { MonthWidget() }),
    WEEK(R.string.widget_week, WeekWidgetReceiver::class.java, Pick.NONE, true, false, { WeekWidget() }),
    AGENDA(R.string.widget_agenda, AgendaWidgetReceiver::class.java, Pick.NONE, true, false, { AgendaWidget() }),
    COUNTDOWN(R.string.widget_countdown, CountdownWidgetReceiver::class.java, Pick.COUNTDOWN, true, false, { CountdownWidget() }),
    FOLDER(R.string.widget_folder, FolderWidgetReceiver::class.java, Pick.FOLDER, false, false, { FolderWidget() }),
    MINI(R.string.widget_mini, MiniWidgetReceiver::class.java, Pick.NONE, true, false, { MiniCalendarWidget() }),
    TIMETABLE(R.string.widget_timetable, TimetableWidgetReceiver::class.java, Pick.NONE, true, false, { TimetableWidget() }),
    QUICK(R.string.widget_quick, QuickWidgetReceiver::class.java, Pick.NONE, false, false, { QuickNoteWidget() });

    fun component(c: Context) = ComponentName(c, receiver)
}

object WidgetRegistry {
    val kinds: List<WidgetKind> get() = WidgetKind.entries

    fun kindOf(c: Context, widgetId: Int): WidgetKind? {
        val p = AppWidgetManager.getInstance(c).getAppWidgetInfo(widgetId)?.provider ?: return null
        return kinds.firstOrNull { it.receiver.name == p.className }
    }

    /** Ids of every placed widget of [kind]. */
    fun ids(c: Context, kind: WidgetKind): IntArray = AppWidgetManager.getInstance(c).getAppWidgetIds(kind.component(c))

    suspend fun updateAll(c: Context) {
        for (k in kinds) if (ids(c, k).isNotEmpty()) runCatching { k.make().updateAll(c) }
    }
}
