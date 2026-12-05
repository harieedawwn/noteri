package vn.noteri.widget

import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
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
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import vn.noteri.R
import java.time.LocalDate

/** One row of the list: a section title or a line. */
private sealed interface Row2 {
    data class Title(val text: String, val warn: Boolean = false) : Row2
    data class Item(val line: AgendaLine) : Row2
}

/** "Hôm nay": upcoming events, then to-dos, then overdue ones; round buttons (44dp targets) toggle a to-do without opening the app. */
class AgendaWidget : GlanceAppWidget() {
    override val sizeMode = responsive(2 to 2, 4 to 2, 2 to 3, 4 to 3, 2 to 4, 4 to 4)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val sections = WidgetData.agendaSections(c)
        val pal = context.widgetPalette(style)
        provideContent { Content(context, style, pal, sections) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle, pal: WidgetPalette, sections: AgendaSections) {
        val size = LocalSize.current
        val g = size.grow(BASE_W, BASE_H) * style.textScale
        val rows = rows(context, sections, titles = size.rows >= 3)
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(horizontal = Space.m).padding(top = Space.s)) {
                val d = LocalDate.now()
                Row(GlanceModifier.fillMaxWidth().clickable(actionStartActivity(WidgetIntents.link(context, "noteri://today"))), verticalAlignment = Alignment.CenterVertically) {
                    Text("${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}",
                        GlanceModifier.defaultWeight(), textStyle(pal.textP(), 15f, g, FontWeight.Bold), maxLines = 1)
                    // "+" opens the day sheet of today, which adds a to-do or an event.
                    Box(GlanceModifier.size(WidgetDims.d44).clickable(actionStartActivity(WidgetIntents.day(context, d))), Alignment.Center) {
                        Box(GlanceModifier.size(WidgetDims.d28).cornerRadius(WidgetDims.d14).background(pal.accentP()), Alignment.Center) {
                            Text("+", style = textStyle(fixed(androidx.compose.ui.graphics.Color.White), 18f, 1f, FontWeight.Medium))
                        }
                    }
                }
                if (rows.isEmpty()) {
                    Text(context.getString(R.string.widget_agenda_empty), style = textStyle(pal.text2P(), 12f, g))
                } else LazyColumn(GlanceModifier.fillMaxSize()) {
                    items(rows.size) { i ->
                        when (val r = rows[i]) {
                            is Row2.Title -> Text(r.text, GlanceModifier.fillMaxWidth().padding(top = Space.xs), textStyle(if (r.warn) fixed(Urgency.NEAR.color!!) else pal.text2P(), 11f, g, FontWeight.Medium), maxLines = 1)
                            is Row2.Item -> Line(r.line, pal, g, size.cols >= 3)
                        }
                    }
                }
            }
        }
    }

    private fun rows(context: Context, s: AgendaSections, titles: Boolean): List<Row2> = buildList {
        fun section(titleRes: Int, lines: List<AgendaLine>, warn: Boolean = false) {
            if (lines.isEmpty()) return
            if (titles) add(Row2.Title(context.getString(titleRes), warn))
            lines.forEach { add(Row2.Item(it)) }
        }
        section(R.string.widget_agenda_events, s.events)
        section(R.string.widget_agenda_todos, s.todos)
        section(R.string.widget_agenda_overdue, s.overdue, warn = true)
    }

    @Composable
    private fun Line(l: AgendaLine, pal: WidgetPalette, g: Float, wide: Boolean) {
        Row(GlanceModifier.fillMaxWidth().height(WidgetDims.d44), verticalAlignment = Alignment.CenterVertically) {
            val id = l.todoId
            if (id != null) {
                // The target is 44dp; the drawn box stays 18dp.
                Box(GlanceModifier.size(WidgetDims.d44).clickable(actionRunCallback<ToggleTodoCallback>(actionParametersOf(WidgetKeys.todoId to id))), Alignment.Center) {
                    Box(GlanceModifier.size(Space.l + WidgetDims.d2).cornerRadius(Space.s).background(if (l.done) pal.accentP() else pal.text2P()).padding(WidgetDims.ring)) {
                        Box(GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d7).background(if (l.done) pal.accentP() else pal.bgP())) {}
                    }
                }
            } else {
                Box(GlanceModifier.size(WidgetDims.d44, WidgetDims.d28), Alignment.Center) {
                    Box(GlanceModifier.size(Space.xs, Space.xl).cornerRadius(WidgetDims.d2).background(l.color?.let { fixed(androidx.compose.ui.graphics.Color(it)) } ?: pal.accentP())) {}
                }
            }
            val base = textStyle(if (l.done) pal.text2P() else pal.textP(), 13f, g)
            Text(l.text.ifBlank { "·" }, GlanceModifier.defaultWeight(), if (l.done) base.copy(textDecoration = TextDecoration.LineThrough) else base, maxLines = if (wide) 2 else 1)
            (l.time ?: l.overdue)?.let { Text(it, GlanceModifier.padding(start = Space.xs), textStyle(if (l.overdue != null) fixed(Urgency.NEAR.color!!) else pal.text2P(), 11f, g)) }
        }
    }

    private companion object {
        const val BASE_W = 110f
        const val BASE_H = 110f
    }
}
