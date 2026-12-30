package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import vn.noteri.R
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import java.time.LocalDate

/** Today's lines and the colour the user gave today. */
data class AgendaData(val sections: AgendaSections, val day: LocalDate = LocalDate.now(), val dayColor: Int? = null)

/** "Hôm nay": events, to-dos, then overdue ones as tight rows; a tap on a box ticks it without opening the app. */
class AgendaWidget : NoteriWidget<AgendaData>() {
    private sealed interface Item {
        data class Title(val text: String, val warn: Boolean) : Item
        data class Line(val line: AgendaLine) : Item
    }

    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): AgendaData {
        val c = context.container; val d = LocalDate.now()
        return AgendaData(WidgetData.agendaSections(c), d, WidgetData.calendar(c, listOf(d)).marks[d.toString()]?.color)
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: AgendaData) {
        val size = LocalSize.current; val s = style.textScale
        val narrow = size.w < NARROW
        val title = if (size.w < TINY) "${d.day.dayOfMonth}/${d.day.monthValue}" else dayTitle(d.day, narrow)
        val head = if (size.h < SHORT) HEAD_SHORT else HEAD
        val free = size.h - head - EDGE
        val each = maxOf(rowDp(WidgetType.BODY, s) + LINE_GAP, LINE_MIN)
        val count = d.sections.events.size + d.sections.todos.size + d.sections.overdue.size
        // Section names only when they cost no line of content.
        val rows = rows(context, d.sections, titles = count * each + 3 * rowDp(WidgetType.SMALL, s) <= free)
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(horizontal = WidgetDims.d10).padding(top = Space.xs)) {
                Row(GlanceModifier.fillMaxWidth().height(head.dp), verticalAlignment = Alignment.CenterVertically) {
                    val own = d.dayColor?.let { DayColors.all.getOrNull(it) }
                    val open = GlanceModifier.clickable(actionStartActivity(WidgetIntents.link(context, "noteri://today")))
                    Box(GlanceModifier.defaultWeight()) {
                        if (own != null) Box(open.cornerRadius(WidgetDims.d9).background(fixed(own)).padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d2)) {
                            Text(title, style = bold(fixed(vn.noteri.core.design.onDayColor(own)), WidgetType.TITLE, s), maxLines = 1)
                        } else Text(title, open, bold(pal.textP(), WidgetType.TITLE, s), maxLines = 1)
                    }
                    Box(GlanceModifier.size(if (narrow) WidgetDims.d26 else WidgetDims.d40, head.dp).clickable(actionStartActivity(WidgetIntents.day(context, d.day))), Alignment.CenterEnd) {
                        Box(GlanceModifier.size(WidgetDims.d22).cornerRadius(WidgetDims.d14).background(pal.accentP()), Alignment.Center) { WidgetGlyph(NoteriIcons.Plus, pal.onAccentP(), WidgetDims.d14, context.getString(R.string.widget_agenda_add)) }
                    }
                }
                when {
                    rows.isEmpty() -> Text(context.getString(R.string.widget_agenda_empty), GlanceModifier.padding(top = Space.xs), textStyle(pal.text2P(), WidgetType.BODY, s))
                    // A list that fits is drawn as plain rows: it appears with the widget instead of a moment later.
                    rows.size <= MAX_PLAIN && rows.size * each <= free -> Column(GlanceModifier.fillMaxSize()) { for (r in rows) Draw(r, pal, s, each, narrow) }
                    else -> LazyColumn(GlanceModifier.fillMaxSize()) { items(rows.size) { Draw(rows[it], pal, s, each, narrow) } }
                }
            }
        }
    }

    private fun rows(context: Context, s: AgendaSections, titles: Boolean): List<Item> = buildList {
        fun section(name: Int, lines: List<AgendaLine>, warn: Boolean = false) {
            if (lines.isEmpty()) return
            if (titles) add(Item.Title(context.getString(name), warn))
            lines.forEach { add(Item.Line(it)) }
        }
        section(R.string.widget_agenda_events, s.events)
        section(R.string.widget_agenda_todos, s.todos)
        section(R.string.widget_agenda_overdue, s.overdue, warn = true)
    }

    @Composable
    private fun Draw(r: Item, pal: WidgetPalette, s: Float, each: Float, narrow: Boolean) = when (r) {
        is Item.Title -> Text(r.text, GlanceModifier.fillMaxWidth().padding(top = WidgetDims.d2), textStyle(if (r.warn) fixed(Urgency.NEAR.color!!) else pal.text2P(), WidgetType.SMALL, s, FontWeight.Medium), maxLines = 1)
        is Item.Line -> Line(r.line, pal, s, each, narrow)
    }

    @Composable
    private fun Line(l: AgendaLine, pal: WidgetPalette, s: Float, each: Float, narrow: Boolean) {
        val id = l.todoId
        val row = GlanceModifier.fillMaxWidth().height(each.dp)
        // The whole row ticks a to-do: a bigger target than any box would be.
        Row(if (id != null) row.clickable(actionRunCallback<ToggleTodoCallback>(actionParametersOf(WidgetKeys.todoId to id))) else row, verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(MARK, each.dp), Alignment.CenterStart) {
                if (id != null) WidgetGlyph(if (l.done) NoteriIcons.CheckBox else NoteriIcons.BoxEmpty, if (l.done) pal.accentP() else pal.text2P(), WidgetDims.d14)
                else Bar(l.color?.let { fixed(Color(it)) } ?: pal.accentP(), WidgetDims.d14)
            }
            if (!narrow && l.time != null) Text(l.time, GlanceModifier.padding(end = WidgetDims.d6), textStyle(pal.text2P(), WidgetType.SMALL, s, FontWeight.Medium), maxLines = 1)
            val base = textStyle(if (l.done) pal.text2P() else pal.textP(), WidgetType.BODY, s)
            Text(l.text.ifBlank { "·" }, GlanceModifier.defaultWeight(), if (l.done) base.copy(textDecoration = TextDecoration.LineThrough) else base, maxLines = 1)
            l.overdue?.let { Text(it, GlanceModifier.padding(start = Space.xs), textStyle(fixed(Urgency.NEAR.color!!), WidgetType.SMALL, s), maxLines = 1) }
        }
    }

    private companion object {
        const val NARROW = 190f
        const val TINY = 130f
        const val SHORT = 130f
        const val HEAD = 32f
        const val HEAD_SHORT = 26f
        const val EDGE = 10f
        const val LINE_GAP = 5f
        const val LINE_MIN = 21f
        const val MAX_PLAIN = 9
        val MARK = WidgetDims.d18
    }
}
