package vn.noteri.widget

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import java.time.LocalDate

/**
 * Repository data changes → every widget refreshes, debounced 500 ms (docs/spec/widgets.md "Rendering + updates").
 * While the app is on screen nobody sees the widgets, and every autosave would redraw all of them under the pen: changes
 * wait until the app leaves the screen, then the widgets refresh once.
 * Watches to-dos, documents, folders, cards, the timetable, day marks and the device calendar (events added here or elsewhere).
 */
class WidgetUpdater(private val context: Context, private val c: AppContainer, private val scope: CoroutineScope) {
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch(Dispatchers.Default) {
            val today = LocalDate.now()
            val marks = c.today.marks(today.minusDays(MARK_PAST_DAYS), today.plusDays(MARK_FUTURE_DAYS))
            combine(listOf<Flow<Any?>>(c.today.todos, c.library.docs, c.library.folders, c.today.cards, c.today.timetable, marks, calendarChanges(context))) { }
                .debounce(DEBOUNCE_MS)
                .conflate()
                .collect { AppVisible.state.first { !it }; WidgetRegistry.updateAll(context) }
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 500L
        const val MARK_PAST_DAYS = 400L
        const val MARK_FUTURE_DAYS = 800L
    }
}

/** Emits when the device calendar changes (silently never when the permission is missing). */
internal fun calendarChanges(context: Context): Flow<Unit> = callbackFlow {
    val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { trySend(Unit) }
    }
    val ok = runCatching { context.contentResolver.registerContentObserver(CalendarContract.Events.CONTENT_URI, true, obs) }.isSuccess
    awaitClose { if (ok) context.contentResolver.unregisterContentObserver(obs) }
}.onStart { emit(Unit) }
