package vn.noteri.widget

import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import vn.noteri.R
import java.time.LocalDate

/** "Hôm nay": next events and to-dos; the round buttons toggle a to-do without opening the app. */
class AgendaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val lines = WidgetData.agendaToday(c)
        provideContent { Content(context, style, lines) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, lines: List<AgendaLine>) {
        val pal = WidgetPalette.of(style)
        val s = style.textScale
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(Space.m)
                .clickable(actionStartActivity(WidgetIntents.link(context, "noteri://today")))) {
                val d = LocalDate.now()
                Text("${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}",
                    style = textStyle(pal.textP(), 15f, s, FontWeight.Bold))
                Spacer(GlanceModifier.size(Space.xs))
                if (lines.isEmpty()) {
                    Text(context.getString(R.string.widget_agenda_empty), style = textStyle(pal.text2P(), 12f, s))
                } else LazyColumn(GlanceModifier.fillMaxSize()) {
                    items(lines.size) { i -> Line(lines[i], pal, s) }
                }
            }
        }
    }

    @Composable
    private fun Line(l: AgendaLine, pal: WidgetPalette, s: Float) {
        Row(GlanceModifier.fillMaxWidth().padding(vertical = WidgetDims.d3), verticalAlignment = Alignment.CenterVertically) {
            val id = l.todoId
            if (id != null) {
                Box(GlanceModifier.size(WidgetDims.d22).clickable(actionRunCallback<ToggleTodoCallback>(actionParametersOf(WidgetKeys.todoId to id))), Alignment.Center) {
                    Box(GlanceModifier.size(Space.l).cornerRadius(Space.s).background(if (l.done) pal.accentP() else pal.text2P()).padding(WidgetDims.ring)) {
                        Box(GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d7).background(if (l.done) pal.accentP() else pal.bgP())) {}
                    }
                }
            } else {
                Box(GlanceModifier.size(WidgetDims.d22), Alignment.Center) {
                    Box(GlanceModifier.size(Space.xs, Space.l).cornerRadius(WidgetDims.d2).background(l.color?.let { fixed(androidx.compose.ui.graphics.Color(it)) } ?: pal.accentP())) {}
                }
            }
            Spacer(GlanceModifier.width(WidgetDims.d6))
            val base = textStyle(if (l.done) pal.text2P() else pal.textP(), 13f, s)
            Text(l.text.ifBlank { "·" }, GlanceModifier.defaultWeight(), if (l.done) base.copy(textDecoration = TextDecoration.LineThrough) else base, maxLines = 2)
            l.time?.let { Text(it, style = textStyle(pal.text2P(), 11f, s)) }
        }
    }
}
