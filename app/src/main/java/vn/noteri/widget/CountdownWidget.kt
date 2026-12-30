package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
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
import androidx.glance.unit.ColorProvider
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

/** "Đếm ngược": the number of days, coloured by urgency, and what it counts to. The number takes only the room the words leave. */
class CountdownWidget : NoteriWidget<CountdownData>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): CountdownData {
        val card = context.container.today.cards.first().firstOrNull { it.id == style.contentId && it.cardType() == CardType.COUNTDOWN }
        val target = card?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return CountdownData(target?.let { ChronoUnit.DAYS.between(LocalDate.now(), it).toInt() }, card?.text?.ifBlank { null } ?: context.getString(R.string.today_countdown_default), target)
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: CountdownData) {
        val size = LocalSize.current; val s = style.textScale
        val days = d.days
        WidgetFrame(style, pal) {
            val tap = GlanceModifier.fillMaxSize().clickable(actionStartActivity(if (days == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://today")))
            if (days == null) {
                Box(tap.padding(WidgetDims.d6), Alignment.Center) { Text(context.getString(R.string.widget_pick_countdown), style = textStyle(pal.text2P(), WidgetType.SMALL, s).copy(textAlign = TextAlign.Center), maxLines = 3) }
                return@WidgetFrame
            }
            val u = Urgency.of(days)
            val tone = u.color?.let { fixed(it) } ?: if (u == Urgency.PAST) pal.text2P() else pal.accentP()
            val number = if (days == 0 && size.w >= WORD_MIN) context.getString(R.string.widget_countdown_today) else Math.abs(days).toString()
            val unit = when { days == 0 -> null; days > 0 -> context.getString(R.string.widget_days_left); else -> context.getString(R.string.widget_days_passed) }
            when {
                size.w < TINY -> Box(tap, Alignment.Center) { Text(number, style = bold(tone, (size.w * 0.42f).coerceIn(13f, 24f), s), maxLines = 1) }
                size.h < SHORT || size.w > size.h * 1.7f -> Wide(tap, d, size, number, unit, tone, pal, s)
                else -> Tall(tap, d, size, number, unit, tone, pal, s, days)
            }
        }
    }

    /** Number on the left, words on the right. */
    @Composable
    private fun Wide(tap: GlanceModifier, d: CountdownData, size: DpSize, number: String, unit: String?, tone: ColorProvider, pal: WidgetPalette, s: Float) {
        val sp = minOf(size.h * 0.52f, size.w * 0.3f / (number.length * 0.55f)).coerceIn(15f, 60f)
        Row(tap.padding(horizontal = Space.m), verticalAlignment = Alignment.CenterVertically) {
            Text(number, style = bold(tone, sp, 1f), maxLines = 1)
            Spacer(GlanceModifier.width(WidgetDims.d10))
            Column(GlanceModifier.defaultWeight()) {
                val lines = if (size.h >= SHORT) 2 else 1
                Text(d.title, style = bold(pal.textP(), WidgetType.BODY, s), maxLines = lines)
                val date = d.date?.takeIf { size.h >= SHORT }?.let { dayTitle(it, false) }
                Text(listOfNotNull(unit, date).joinToString(" · "), style = textStyle(pal.text2P(), WidgetType.SMALL, s), maxLines = 1)
            }
        }
    }

    @Composable
    private fun Tall(tap: GlanceModifier, d: CountdownData, size: DpSize, number: String, unit: String?, tone: ColorProvider, pal: WidgetPalette, s: Float, days: Int) {
        val bar = size.h >= BAR_MIN; val lines = if (size.h >= BAR_MIN) 2 else 1
        val words = rowDp(WidgetType.SMALL, s) + rowDp(WidgetType.BODY, s, lines) + if (bar) 14f else 0f
        val sp = minOf((size.h - 16f - words) / 1.42f, size.w * 0.8f / (number.length * 0.6f)).coerceIn(16f, 84f)
        Column(tap.padding(Space.s), Alignment.CenterVertically, Alignment.CenterHorizontally) {
            Text(number, style = bold(tone, sp, 1f), maxLines = 1)
            if (unit != null) Text(unit, style = textStyle(pal.text2P(), WidgetType.SMALL, s), maxLines = 1)
            Text(d.title, GlanceModifier.fillMaxWidth(), bold(pal.textP(), WidgetType.BODY, s).copy(textAlign = TextAlign.Center), maxLines = lines)
            if (bar) {
                val w = size.width - Space.l * 2
                Spacer(GlanceModifier.height(Space.s))
                Box(GlanceModifier.width(w).height(WidgetDims.d3).cornerRadius(WidgetDims.d2).background(pal.lineP())) {
                    Box(GlanceModifier.width(w * Urgency.fill(days)).height(WidgetDims.d3).cornerRadius(WidgetDims.d2).background(tone)) {}
                }
            }
        }
    }

    private companion object { const val TINY = 84f; const val SHORT = 84f; const val BAR_MIN = 150f; const val WORD_MIN = 150f }
}
