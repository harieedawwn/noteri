package vn.noteri.feature.calendar

import java.time.LocalDate
import vn.noteri.feature.calendar.drag.eventKey
import vn.noteri.feature.today.todosFor
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import vn.noteri.R
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.Todo
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.formatMinutes
import java.time.Instant
import java.time.ZoneId

/** An event row: colour bar, time column, title (2 lines) and place. */
@Composable
fun EventRow(e: AgendaItem, zone: ZoneId, onClick: () -> Unit, modifier: Modifier = Modifier, showTime: Boolean = true) {
    val c = NoteriTheme.colors
    val time = if (e.allDay) stringResource(R.string.today_all_day) else
        Instant.ofEpochMilli(e.begin).atZone(zone).let { formatMinutes(it.hour * 60 + it.minute) }
    Row(modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).clickable(onClick = onClick).padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(CalendarDims.eventBarWidth).height(Sizes.touchMin).background(Color(e.color or OPAQUE_ARGB), RoundedCornerShape(CalendarDims.chipRadius)))
        if (showTime) Text(time, style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, modifier = Modifier.width(Sizes.agendaTime).padding(start = Space.m))
        Column(Modifier.weight(1f).padding(start = if (showTime) Sizes.none else Space.m)) {
            Text(e.title.ifBlank { "—" }, style = NoteriTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            e.location?.let { Text(it, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

private const val OPAQUE_ARGB = 0xFF000000.toInt()

/** A to-do row: check circle (tap = done), text (3 lines, tap = [onOpen]), optional time. Long text and multi-line notes stay readable. */
@Composable
fun TaskRow(t: Todo, onToggle: () -> Unit, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val c = NoteriTheme.colors
    Row(modifier.fillMaxWidth().heightIn(min = Sizes.touch), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(Sizes.touchMin).clip(CircleShape).clickable(onClick = onToggle)
                .semantics { role = Role.Checkbox; contentDescription = t.text },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(Sizes.checkCircle).background(if (t.done) c.accent else Color.Transparent, CircleShape).border(Sizes.ring, if (t.done) c.accent else c.ink2, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (t.done) Icon(NoteriIcons.Check, null, tint = c.onAccent, modifier = Modifier.size(Sizes.checkIcon)) }
        }
        Column(Modifier.weight(1f).heightIn(min = Sizes.touchMin).then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).padding(vertical = Space.xs), verticalArrangement = Arrangement.Center) {
            Text(
                t.text, style = NoteriTheme.type.body, color = if (t.done) c.ink2 else c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
                textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
            )
            t.time?.let { Text(formatMinutes(it), style = NoteriTheme.type.caption, color = c.ink2) }
        }
        trailing()
    }
}

/** Events (colour bar + time), tasks (check circles) and the day note of [day]. */
@Composable
fun AgendaOfDay(ctx: CalCtx, day: LocalDate, a: CalActions, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val events = ctx.eventsOn(day)
    val tasks = remember(ctx, day) { todosFor(ctx.allTodos, day, ctx.today) }
    val note = ctx.markOn(day)?.note
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.screen)) {
        if (events.isEmpty() && tasks.isEmpty() && note == null) {
            Text(stringResource(R.string.cal_agenda_empty), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.l))
        }
        events.forEach { e -> key(eventKey(e)) { EventRow(e, ctx.zone, { a.onOpenEvent(e) }, Modifier.dragEvent(e, day, ctx.zone)) } }
        tasks.forEach { t -> key(t.id) { TaskRow(t, { a.onToggleTask(t) }, Modifier.dragTodo(t, day), onOpen = { a.onOpenTodo(t) }) } }
        note?.let { Text(it, style = NoteriTheme.type.body.copy(fontStyle = FontStyle.Italic), color = c.ink2, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = Space.s)) }
    }
}
