package vn.noteri.widget

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import vn.noteri.AppContainer

/** Repository data changes → every widget refreshes, debounced 500 ms (docs/spec/widgets.md "Rendering + updates"). */
class WidgetUpdater(private val context: Context, private val c: AppContainer, private val scope: CoroutineScope) {
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            combine(c.today.todos, c.library.docs, c.library.folders, c.today.cards) { _, _, _, _ -> }
                .debounce(DEBOUNCE_MS)
                .collect { WidgetRegistry.updateAll(context) }
        }
    }

    private companion object { const val DEBOUNCE_MS = 500L }
}
