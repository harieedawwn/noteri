package vn.noteri.feature.today.cards

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.Todo
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.CardFrame
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.formatMinutes
import vn.noteri.feature.today.todosFor

/** Room to-dos for the selected day; inline add, tap the circle to check, swipe to delete (with undo in the host). */
@Composable
fun TodoCard(env: CardEnv) {
    val c = NoteriTheme.colors
    val all by env.vm.todos.collectAsState()
    val day by env.vm.selected.collectAsState()
    val shown = remember(all, day) { todosFor(all, day, env.vm.today) }
    var draft by remember { mutableStateOf("") }
    val add = { if (draft.isNotBlank()) { env.vm.addTodo(draft, day, null, null); draft = "" } }
    CardFrame(stringResource(R.string.today_card_todo)) {
        Column(Modifier.fillMaxWidth()) {
            if (shown.isEmpty()) Text(stringResource(R.string.today_todo_empty), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(bottom = Space.s))
            shown.take(MAX_SHOWN).forEach { t -> key(t.id) { TodoRow(t, { env.vm.setDone(t.id, !t.done) }, { env.vm.deleteTodo(t) }) } }
            if (shown.size > MAX_SHOWN) Text(stringResource(R.string.today_todo_more, shown.size - MAX_SHOWN), style = NoteriTheme.type.caption, color = c.ink2)
            Row(Modifier.fillMaxWidth().padding(top = Space.s), verticalAlignment = Alignment.CenterVertically) {
                TodayField(draft, { draft = it }, stringResource(R.string.today_todo_hint), Modifier.weight(1f), onDone = add)
                TextAction(stringResource(R.string.today_todo_add), add)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TodoRow(t: Todo, onToggle: () -> Unit, onDelete: () -> Unit) {
    val c = NoteriTheme.colors
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v -> if (v != SwipeToDismissBoxValue.Settled) { onDelete(); true } else false })
    SwipeToDismissBox(state, backgroundContent = { Box(Modifier.fillMaxWidth().background(c.danger.copy(alpha = 0.16f))) }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().background(c.surface).heightIn(min = Sizes.touch), verticalAlignment = Alignment.Top) {
            Check(t.done) { if (!t.done) vn.noteri.core.sound.UiSound.Success.play(); onToggle() }
            Column(Modifier.padding(start = Space.m, top = Space.m, bottom = Space.s).weight(1f)) {
                Text(
                    t.text, style = NoteriTheme.type.body, color = if (t.done) c.ink2 else c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (t.done) TextDecoration.LineThrough else null,
                )
                t.time?.let { Text(formatMinutes(it), style = NoteriTheme.type.caption, color = c.ink2) }
            }
        }
    }
}

@Composable
private fun Check(done: Boolean, onToggle: () -> Unit) {
    val c = NoteriTheme.colors
    val reduced = NoteriTheme.reducedMotion
    val fill by animateColorAsState(if (done) c.accent else androidx.compose.ui.graphics.Color.Transparent, if (reduced) snap() else Motion.standard(Motion.CHECK_MS), label = "check")
    val label = stringResource(R.string.today_todo_done_cd)
    Box(Modifier.size(Sizes.touch).clickable(onClick = onToggle).semantics { role = Role.Checkbox; contentDescription = label }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(Sizes.checkCircle).background(fill, CircleShape).border(Sizes.ring, if (done) c.accent else c.ink2, CircleShape), contentAlignment = Alignment.Center) {
            if (done) Icon(NoteriIcons.Check, null, tint = c.onAccent, modifier = Modifier.size(Sizes.checkIcon))
        }
    }
}

private fun <T> snap() = androidx.compose.animation.core.snap<T>()

private const val MAX_SHOWN = 8
