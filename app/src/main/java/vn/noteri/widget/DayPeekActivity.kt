package vn.noteri.widget

import vn.noteri.core.design.WidgetDims
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.noteri.R
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TodayField
import java.time.LocalDate

/** Translucent day sheet from the month/week widgets: that day's events and to-dos, the day colour, "Thêm việc". */
class DayPeekActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        val date = intent.getStringExtra(WidgetIntents.EXTRA_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return finish()
        setContent { WidgetTheme(this) { DaySheet(date, onClose = { finish() }) } }
    }

    override fun finish() { super.finish(); overridePendingTransition(0, 0) }
}

@Composable
private fun DaySheet(date: LocalDate, onClose: () -> Unit) {
    val context = LocalContext.current
    val c = NoteriTheme.colors
    val app = context.container
    val scope = rememberCoroutineScope()
    val todos by app.today.todos.collectAsState(initial = emptyList())
    val marks by app.today.marks(date, date).collectAsState(initial = emptyList())
    val events by produceState<List<AgendaItem>>(emptyList(), date) { value = if (app.calendar.canRead()) runCatching { app.calendar.eventsOn(date) }.getOrDefault(emptyList()) else emptyList() }
    val today = todos.filter { it.date == date.toString() }
    val mark = marks.firstOrNull()
    var draft by remember { mutableStateOf("") }
    fun add() { val t = draft; draft = ""; scope.launch { app.today.addTodo(t, date, null, null); WidgetRegistry.updateAll(context) } }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(remember { MutableInteractionSource() }, null) { onClose() }) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = WidgetDims.d560).background(c.surface, Shapes.sheet)
                .clickable(remember { MutableInteractionSource() }, null) {}.navigationBarsPadding().imePadding().padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Text("${CalendarText.weekdayLong(date.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${date.dayOfMonth}/${date.monthValue}/${date.year}", style = NoteriTheme.type.title, color = c.ink)
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                if (events.isEmpty() && today.isEmpty()) item { Text(stringResource(R.string.widget_day_empty), style = NoteriTheme.type.body, color = c.ink2) }
                items(events) { e ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                        Box(Modifier.size(width = Space.xs, height = Space.screen).background(Color(e.color), Shapes.capsule))
                        // The whole title (it wraps) plus time and place, so nothing is cut off like in the small grid cells.
                        Column(Modifier.weight(1f)) {
                            Text(e.title.ifBlank { "·" }, style = NoteriTheme.type.body, color = c.ink)
                            val zone = java.time.ZoneId.systemDefault()
                            fun hm(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().let { "%d:%02d".format(it.hour, it.minute) }
                            val whenText = if (e.allDay) stringResource(R.string.widget_all_day) else "${hm(e.begin)}–${hm(e.end)}"
                            Text(listOfNotNull(whenText, e.location?.takeIf { it.isNotBlank() }).joinToString(" · "), style = NoteriTheme.type.caption, color = c.ink2)
                        }
                    }
                }
                items(today, key = { it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = Sizes.touchMin).clickable { scope.launch { WidgetActions.toggleTodo(app, t.id); WidgetRegistry.updateAll(context) } },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
                    ) {
                        Box(Modifier.size(Space.screen).background(if (t.done) c.accent else c.surface2, CircleShape))
                        Text(t.text, Modifier.weight(1f), style = NoteriTheme.type.body, color = if (t.done) c.ink2 else c.ink, textDecoration = if (t.done) TextDecoration.LineThrough else null)
                        t.time?.let { m -> Text("%d:%02d".format(m / 60, m % 60), style = NoteriTheme.type.caption, color = c.ink2) }
                    }
                }
            }
            ColorDots(listOf<Pair<Int?, Color?>>(null to null) + DayColors.all.mapIndexed { i, col -> i to col }, mark?.color, { picked ->
                scope.launch { app.today.setMark(date, if (picked == mark?.color) null else picked, mark?.note, mark?.important ?: false); WidgetRegistry.updateAll(context) }
            })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                TodayField(draft, { draft = it }, stringResource(R.string.widget_add_todo_hint), Modifier.weight(1f), onDone = { add() })
                TextAction(stringResource(R.string.widget_add_todo), { add() })
            }
        }
    }
}
