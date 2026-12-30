package vn.noteri.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import vn.noteri.App
import vn.noteri.AppContainer

internal val Context.container: AppContainer get() = (applicationContext as App).container

/** Data changes the widgets trigger; kept free of Glance so tests call them directly. */
object WidgetActions {
    suspend fun toggleTodo(c: AppContainer, todoId: Long) {
        val t = c.db.todos().get(todoId) ?: return
        c.today.setDone(todoId, !t.done)
    }

    suspend fun shiftMonth(store: WidgetStyleStore, widgetId: Int, delta: Int) {
        store.setMonthOffset(widgetId, store.monthOffset(widgetId) + delta)
    }
}

/** Agenda check button: toggles the to-do, then every widget refreshes (also through the repository flow). */
class ToggleTodoCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WidgetKeys.todoId] ?: return
        WidgetActions.toggleTodo(context.container, id)
        WidgetRegistry.updateAll(context)
    }
}

/** Month ‹ › buttons: change the shown month in place. */
class ShiftMonthCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[WidgetKeys.delta] ?: return
        val wid = androidx.glance.appwidget.GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        WidgetActions.shiftMonth(context.container.widgetStyles, wid, delta)
        WidgetRefresh.bump()
        MonthWidget().update(context, glanceId)
    }
}

/** Box of a typed note on the note widget. */
class ToggleNoteCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WidgetKeys.noteId] ?: return; val line = parameters[WidgetKeys.line] ?: return
        context.container.notes.toggle(id, line)
        WidgetRegistry.updateAll(context)
    }
}

object WidgetKeys {
    val noteId = ActionParameters.Key<String>("noteId")
    val line = ActionParameters.Key<Int>("line")
    val todoId = ActionParameters.Key<Long>("todoId")
    val delta = ActionParameters.Key<Int>("delta")
}
