package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.formatMinutes
import vn.noteri.feature.today.longVi
import java.time.LocalDate
import java.time.LocalTime

/** What the preview chips of a parsed entry say, in order (date, time, kind, reminder, flags). Pure so it can be tested. */
sealed interface PreviewPart {
    data class Text(val text: String) : PreviewPart
    data class Reminder(val minutes: Int) : PreviewPart
    data object AllDay : PreviewPart
    data object Important : PreviewPart
    data class Kind(val event: Boolean) : PreviewPart
}

fun previewParts(p: ParsedEntry, fallbackDay: LocalDate, canWriteEvents: Boolean): List<PreviewPart> {
    if (p.title.isBlank() && !p.understood) return emptyList()
    val out = ArrayList<PreviewPart>()
    out += PreviewPart.Text((p.date ?: fallbackDay).longVi())
    p.time?.let { out += PreviewPart.Text(formatMinutes(it)) }
    if (p.allDay) out += PreviewPart.AllDay
    p.reminderMinutes?.let { out += PreviewPart.Reminder(it) }
    if (p.important) out += PreviewPart.Important
    out += PreviewPart.Kind(canWriteEvents && (p.time != null || p.allDay))
    return out
}

/** The single "Thêm: …" field: shows what it understood (date, time, reminder…) before saving. */
@Composable
fun QuickAddBar(today: LocalDate, fallbackDay: LocalDate, monday: Boolean, canWriteEvents: Boolean, onAdd: (ParsedEntry) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    var text by remember { mutableStateOf("") }
    val parsed = remember(text, today, monday) { NlDateParser.parse(text, today, LocalTime.now().let { it.hour * 60 + it.minute }, monday) }
    val parts = remember(parsed, fallbackDay, canWriteEvents) { previewParts(parsed, fallbackDay, canWriteEvents) }
    val ready = parsed.title.isNotBlank()
    fun submit() { if (ready) { onAdd(parsed); text = "" } }
    Column(modifier.fillMaxWidth().background(c.bg).padding(horizontal = Space.screen, vertical = Space.xs)) {
        if (text.isNotBlank() && parts.isNotEmpty()) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) { parts.forEach { PreviewChip(it) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TodayField(text, { text = it }, stringResource(R.string.cal_quick_hint), Modifier.weight(1f), onDone = ::submit)
            Box(
                Modifier.padding(start = Space.s).size(Sizes.touch).background(if (ready) c.accent else c.surface2, CircleShape)
                    .clickable(enabled = ready, onClick = ::submit).semantics { role = Role.Button; contentDescription = "" },
                contentAlignment = Alignment.Center,
            ) { Icon(NoteriIcons.Plus, stringResource(R.string.cal_quick_add), tint = if (ready) c.onAccent else c.ink2, modifier = Modifier.size(Sizes.icon)) }
        }
    }
}

@Composable
private fun PreviewChip(p: PreviewPart) {
    val c = NoteriTheme.colors
    val label = when (p) {
        is PreviewPart.Text -> p.text
        PreviewPart.AllDay -> stringResource(R.string.today_all_day)
        PreviewPart.Important -> stringResource(R.string.cal_preview_important)
        is PreviewPart.Kind -> stringResource(if (p.event) R.string.cal_preview_event else R.string.cal_preview_task)
        is PreviewPart.Reminder -> when {
            p.minutes == 0 -> stringResource(R.string.cal_preview_on_time)
            p.minutes % MIN_PER_DAY == 0 -> stringResource(R.string.cal_preview_reminder_d, p.minutes / MIN_PER_DAY)
            p.minutes % MIN_PER_HOUR == 0 -> stringResource(R.string.cal_preview_reminder_h, p.minutes / MIN_PER_HOUR)
            else -> stringResource(R.string.cal_preview_reminder, p.minutes)
        }
    }
    val kind = p is PreviewPart.Kind
    Text(
        label, style = NoteriTheme.type.caption, color = if (kind) c.onAccent else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.heightIn(min = CalendarDims.squareButton - Space.s).background(if (kind) c.accent else c.surface2, Shapes.capsule)
            .padding(horizontal = Space.m, vertical = Space.xs + CalendarDims.cellPad),
    )
}

private const val MIN_PER_HOUR = 60
private const val MIN_PER_DAY = 1440
