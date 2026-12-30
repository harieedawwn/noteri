package vn.noteri.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Counts data changes. A Glance session stays alive for most of a minute after an update and does not run `provideGlance`
 * again in that time, so a widget must read this inside its content or it keeps showing what it loaded first
 * (a day coloured right after another edit stayed white).
 */
object WidgetRefresh {
    internal val count = MutableStateFlow(0)
    fun bump() { count.value++ }
}

/** Base of every widget: [load] reads the data, [Draw] draws it for the exact box the launcher gave (no blown-up small layout). */
abstract class NoteriWidget<D> : GlanceAppWidget() {
    final override val sizeMode: SizeMode = SizeMode.Exact

    abstract suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): D

    @Composable abstract fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: D)

    /** The style the palette is made from; the folder has no background of its own unless the user picked one. */
    open fun paletteStyle(style: WidgetStyle): WidgetStyle = style

    internal class Shown<D>(val style: WidgetStyle, val pal: WidgetPalette, val data: D)

    internal suspend fun read(context: Context, wid: Int, style: WidgetStyle, box: DpSize): Shown<D> =
        Shown(style, context.widgetPalette(paletteStyle(style)), load(context, wid, style, box))

    final override suspend fun provideGlance(context: Context, id: GlanceId) {
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        suspend fun now(): Shown<D> {
            val (w, h) = WidgetSizes.of(context, wid)
            return read(context, wid, context.container.widgetStyles.get(wid), DpSize(w.dp, h.dp))
        }
        val seen = WidgetRefresh.count.value
        val first = now()
        provideContent {
            val n by WidgetRefresh.count.collectAsState()
            val s by produceState(first, n) { if (n != seen) value = now() }
            Draw(context, wid, s.style, s.pal, s.data)
        }
    }
}

/** The same widget outside a launcher: the config screen and the tests draw exactly what the home screen will show. */
internal class StillWidget<D>(private val w: NoteriWidget<D>, private val shown: NoteriWidget.Shown<D>) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
        w.Draw(context, AppWidgetManager.INVALID_APPWIDGET_ID, shown.style, shown.pal, shown.data)
    }
}
