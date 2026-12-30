package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.cardType
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the countdown card shows; [days] is null until a date is picked. */
data class CountdownData(val days: Int?, val title: String, val date: LocalDate?)

/** "Đếm ngược": a big number coloured by urgency, a progress bar and (when wide) the title and date. */
class CountdownWidget : GlanceAppWidget() {
    override val sizeMode = responsive(1 to 1, 2 to 1, 2 to 2, 4 to 2, 4 to 3)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val card = c.today.cards.first().firstOrNull { it.id == style.contentId && it.cardType() == CardType.COUNTDOWN }
        val target = card?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val days = target?.let { ChronoUnit.DAYS.between(LocalDate.now(), it).toInt() }
        val data = CountdownData(days, card?.text?.ifBlank { null } ?: context.getString(R.string.today_countdown_default), target)
        val pal = context.widgetPalette(style)
        provideContent { Content(context, wid, style, pal, data) }
    }

    @Composable
    internal fun Content(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: CountdownData) {
        val size = LocalSize.current
        val g = size.grow(BASE, BASE) * style.textScale
        WidgetFrame(style, pal) {
            val days = d.days
            val tap = if (days == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://today")
            val box = GlanceModifier.fillMaxSize().padding(if (size.cols <= 1) WidgetDims.d6 else Space.m).clickable(actionStartActivity(tap))
            if (days == null) {
                Column(box, Alignment.CenterVertically, Alignment.CenterHorizontally) {
                    Text(context.getString(R.string.widget_pick_countdown), style = textStyle(pal.text2P(), 12f, g).copy(textAlign = TextAlign.Center), maxLines = if (size.cols <= 1) 3 else 2)
                }
                return@WidgetFrame
            }
            val u = Urgency.of(days)
            val tone: Color? = u.color
            val numberColor = if (tone != null) fixed(tone) else if (u == Urgency.PAST) pal.text2P() else pal.accentP()
            val number = if (days == 0 && size.cols > 1) context.getString(R.string.widget_countdown_today) else Math.abs(days).toString()
            val unit = when {
                days == 0 -> null
                days > 0 -> context.getString(R.string.widget_days_left)
                else -> context.getString(R.string.widget_days_passed)
            }
            if (size.rows <= 1 && size.cols >= 2) Wide(context, box, d, number, unit, numberColor, pal, g)
            else Tall(context, box, d, size, number, unit, numberColor, pal, g, style.textScale, days, tone)
        }
    }

    /** One row tall: number on the left, title and unit on the right. */
    @Composable
    private fun Wide(context: Context, box: GlanceModifier, d: CountdownData, number: String, unit: String?, numberColor: androidx.glance.unit.ColorProvider, pal: WidgetPalette, g: Float) {
        Row(box, verticalAlignment = Alignment.CenterVertically) {
            Text(number, style = textStyle(numberColor, WIDE_NUMBER, g, FontWeight.Bold), maxLines = 1)
            Spacer(GlanceModifier.width(Space.s))
            Column(GlanceModifier.defaultWeight()) {
                Text(d.title, style = textStyle(pal.textP(), 12f, g, FontWeight.Medium), maxLines = 1)
                if (unit != null) Text(unit, style = textStyle(pal.text2P(), 10f, g), maxLines = 1)
            }
        }
    }

    @Composable
    private fun Tall(
        context: Context, box: GlanceModifier, d: CountdownData, size: DpSize, number: String, unit: String?,
        numberColor: androidx.glance.unit.ColorProvider, pal: WidgetPalette, g: Float, s: Float, days: Int, tone: Color?,
    ) {
        val tiny = size.cols <= 1
        // The number scales with the shorter side so a full-width widget gets a big figure, never a clipped one.
        val numSp = (minOf(size.width.value, size.height.value) * if (number.length > 3) NUMBER_LONG else NUMBER_SHORT).coerceIn(if (tiny) TINY_MIN else NUMBER_MIN, NUMBER_MAX)
        Column(box, Alignment.CenterVertically, Alignment.CenterHorizontally) {
            Text(number, style = textStyle(numberColor, numSp, s, FontWeight.Bold), maxLines = 1)
            if (unit != null && !tiny) Text(unit, style = textStyle(pal.text2P(), 11f, g))
            if (!tiny) Text(d.title, GlanceModifier.fillMaxWidth(), textStyle(pal.textP(), 12f, g, FontWeight.Medium).copy(textAlign = TextAlign.Center), maxLines = if (size.rows >= 3) 3 else 2)
            if (size.cols >= 4 && d.date != null) {
                Text("${CalendarText.weekdayLong(d.date.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.date.dayOfMonth}/${d.date.monthValue}/${d.date.year}",
                    style = textStyle(pal.text2P(), 11f, g), maxLines = 1)
            }
            if (!tiny && size.rows >= 2) Progress(size, days, tone, pal)
        }
    }

    /** Fills as the date comes closer; the bar is as wide as the box allows. */
    @Composable
    private fun Progress(size: DpSize, days: Int, tone: Color?, pal: WidgetPalette) {
        val w = (size.width - Space.m * 2).coerceAtLeast(WidgetDims.d40)
        val filled = w * Urgency.fill(days)
        Box(GlanceModifier.padding(top = Space.s).width(w).height(WidgetDims.d6).cornerRadius(WidgetDims.d3).background(pal.lineP())) {
            Box(GlanceModifier.width(filled).height(WidgetDims.d6).cornerRadius(WidgetDims.d3).background(tone?.let { fixed(it) } ?: pal.accentP())) {}
        }
    }

    private companion object {
        const val BASE = 110f
        const val WIDE_NUMBER = 26f
        const val NUMBER_SHORT = 0.42f
        const val NUMBER_LONG = 0.3f
        const val NUMBER_MIN = 28f
        const val TINY_MIN = 16f
        const val NUMBER_MAX = 96f
    }
}
