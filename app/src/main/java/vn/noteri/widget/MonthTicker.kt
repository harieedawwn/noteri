package vn.noteri.widget

import android.content.Context
import android.widget.RemoteViews
import vn.noteri.R

/**
 * RemoteViews pieces Glance cannot draw itself (it has no animation API): the rotating ticker line and the pulse frames.
 * The ViewFlippers run inside the launcher, so they cost nothing between widget updates.
 */
internal object MonthTicker {
    fun lines(context: Context, items: List<TickerItem>): List<String> = items.map {
        val name = it.title.ifBlank { context.getString(R.string.cal_important_default) }
        when {
            it.kind == TickerItem.Kind.TODAY_ITEM -> context.getString(R.string.widget_ticker_item, it.time.orEmpty(), name)
            it.days == 0 -> context.getString(R.string.widget_ticker_today, name)
            else -> context.getString(R.string.widget_ticker_days, it.days, name)
        }
    }

    fun ticker(context: Context, lines: List<String>, color: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_ticker)
        for (l in lines) rv.addView(R.id.ticker_flipper, RemoteViews(context.packageName, R.layout.widget_ticker_item).apply {
            setTextViewText(R.id.ticker_text, l)
            setTextColor(R.id.ticker_text, color)
        })
        return rv
    }

    /** Two frames (ring, ring + halo) of one cell that alternate every 1.5 s. */
    fun pulse(context: Context, color: Int): RemoteViews = RemoteViews(context.packageName, R.layout.widget_pulse).apply {
        setInt(R.id.pulse_a, "setColorFilter", color)
        setInt(R.id.pulse_b, "setColorFilter", color)
    }
}
