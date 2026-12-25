package vn.noteri.feature.calendar

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.Todo
import vn.noteri.feature.calendar.drag.DragItem
import vn.noteri.feature.calendar.drag.HitTarget
import vn.noteri.feature.calendar.drag.LocalInPanel
import vn.noteri.feature.calendar.drag.hitTarget
import vn.noteri.feature.today.longVi
import java.time.LocalDate
import java.time.ZoneId

/** A day in any view: tap and long-press behave the same everywhere, and items can be dropped on it. */
@Composable
fun Modifier.dayTarget(day: LocalDate, selected: Boolean, actions: CalActions, note: String? = null): Modifier {
    val cd = day.longVi() + note?.let { ", $it" }.orEmpty()
    return target(HitTarget.Day(day)).clickable { actions.onTapDay(day) }.semantics {
        contentDescription = cd
        this.selected = selected
        onLongClick { actions.onOpenDay(day); true }
    }
}

@Composable
fun Modifier.dragEvent(e: AgendaItem, day: LocalDate, zone: ZoneId): Modifier = target(HitTarget.Item(DragItem.OfEvent(e, day, zone)))

@Composable
fun Modifier.dragTodo(t: Todo, day: LocalDate): Modifier = target(HitTarget.Item(DragItem.OfTodo(t, day)))

@Composable
fun Modifier.target(t: HitTarget): Modifier {
    val drag = LocalCalendarDrag.current ?: return this
    return hitTarget(drag, t, LocalInPanel.current)
}
