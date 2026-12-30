package vn.noteri.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.compose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The views a launcher would get for a widget of [style] in a box of [size], with the user's own data. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
internal suspend fun <D> NoteriWidget<D>.still(context: Context, style: WidgetStyle, size: DpSize): RemoteViews =
    StillWidget(this, read(context, AppWidgetManager.INVALID_APPWIDGET_ID, style, size)).compose(context, size = size)

/** The real widget, drawn in the app: what is set up here is what the home screen shows. Touches do nothing. */
@Composable
fun LiveWidget(kind: WidgetKind, style: WidgetStyle, size: DpSize, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val views by produceState<RemoteViews?>(null, kind, style, size) {
        value = withContext(Dispatchers.Default) { runCatching { kind.make().still(context, style, size) }.getOrNull() } ?: value
    }
    Box(modifier.size(size)) {
        AndroidView({ FrameLayout(it) }, Modifier.fillMaxSize(), update = { f -> views?.let { v -> runCatching { v.apply(f.context, f) }.onSuccess { f.removeAllViews(); f.addView(it) } } })
        Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } })
    }
}
