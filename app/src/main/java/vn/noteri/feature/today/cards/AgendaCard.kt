package vn.noteri.feature.today.cards

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.CardFrame
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.formatMinutes
import java.time.Instant
import java.time.ZoneId

/** Events of the selected day from the device calendar, or a "connect" button without permission. */
@Composable
fun AgendaCard(env: CardEnv) {
    val c = NoteriTheme.colors
    val granted by env.vm.calendarGranted.collectAsState()
    val items by env.vm.agenda.collectAsState()
    val denials by env.vm.permissionDenials.collectAsState()
    val ctx = LocalContext.current
    CardFrame(
        stringResource(R.string.today_card_agenda),
        trailing = {
            if (granted) Icon(
                NoteriIcons.Plus, stringResource(R.string.today_add_event), tint = c.accent,
                modifier = Modifier.size(Sizes.touch).clickable(onClick = env.onAddEvent).padding(Space.m).semantics { role = Role.Button },
            )
        },
    ) {
        if (!granted) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.today_connect_calendar_hint), style = NoteriTheme.type.body, color = c.ink2)
                val openSettings = denials >= 2
                TextAction(
                    stringResource(if (openSettings) R.string.today_open_app_settings else R.string.today_connect_calendar),
                    {
                        if (openSettings) ctx.startActivity(
                            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        ) else env.requestCalendar()
                    },
                )
            }
        } else if (items.isEmpty()) {
            Text(stringResource(R.string.today_no_events), style = NoteriTheme.type.body, color = c.ink2)
        } else {
            Column { items.forEach { AgendaRow(it) { ctx.openEvent(env.vm, it) } } }
        }
    }
}

private fun android.content.Context.openEvent(vm: vn.noteri.feature.today.TodayViewModel, item: AgendaItem) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, vm.eventUri(item.eventId)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun AgendaRow(item: AgendaItem, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val zone = ZoneId.systemDefault()
    val time = if (item.allDay) stringResource(R.string.today_all_day) else
        Instant.ofEpochMilli(item.begin).atZone(zone).let { formatMinutes(it.hour * 60 + it.minute) }
    val sub = listOfNotNull(
        item.location,
        if (!item.allDay) durationLabel((item.end - item.begin) / 60_000) else null,
    ).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clickable(onClick = onClick).padding(vertical = Space.s),
        verticalAlignment = Alignment.Top,
    ) {
        Text(time, style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, modifier = Modifier.width(Sizes.agendaTime).padding(top = Space.xs / 2))
        Row(Modifier.padding(top = Space.s).size(Sizes.agendaDot).background(Color(item.color or ALPHA), CircleShape)) {}
        Column(Modifier.padding(start = Space.m).weight(1f)) {
            Text(item.title.ifBlank { "—" }, style = NoteriTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val ALPHA = 0xFF000000.toInt()

@Composable
private fun durationLabel(min: Long): String = when {
    min <= 0 -> ""
    min < 60 -> stringResource(R.string.today_duration_min, min.toInt())
    min % 60 == 0L -> stringResource(R.string.today_duration_h, (min / 60).toInt())
    else -> stringResource(R.string.today_duration_hm, (min / 60).toInt(), (min % 60).toInt())
}
