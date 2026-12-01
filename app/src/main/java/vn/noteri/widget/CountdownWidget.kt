package vn.noteri.widget

import vn.noteri.core.design.Space
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.cardType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** "Đếm ngược": days until the chosen Hôm nay countdown. */
class CountdownWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val card = c.today.cards.first().firstOrNull { it.id == style.contentId && it.cardType() == CardType.COUNTDOWN }
        val target = card?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val days = target?.let { ChronoUnit.DAYS.between(LocalDate.now(), it).toInt() }
        val title = card?.text?.ifBlank { null } ?: context.getString(R.string.today_countdown_default)
        provideContent { Content(context, wid, style, days, title) }
    }

    @Composable
    private fun Content(context: Context, wid: Int, style: WidgetStyle, days: Int?, title: String) {
        val pal = WidgetPalette.of(style)
        val s = style.textScale
        WidgetFrame(style, pal) {
            val tap = if (days == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://today")
            Column(GlanceModifier.fillMaxSize().padding(Space.s).clickable(actionStartActivity(tap)), Alignment.CenterVertically, Alignment.CenterHorizontally) {
                if (days == null) {
                    Text(context.getString(R.string.widget_pick_countdown), style = textStyle(pal.text2P(), 12f, s).copy(textAlign = TextAlign.Center))
                } else {
                    Text(Math.abs(days).toString(), style = textStyle(pal.accentP(), 34f, s, FontWeight.Bold))
                    Text(context.getString(if (days >= 0) R.string.widget_days_left else R.string.widget_days_passed), style = textStyle(pal.text2P(), 11f, s))
                    Text(title, style = textStyle(pal.textP(), 12f, s, FontWeight.Medium).copy(textAlign = TextAlign.Center), maxLines = 2)
                }
            }
        }
    }
}
