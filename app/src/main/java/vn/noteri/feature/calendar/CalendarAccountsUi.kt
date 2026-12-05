package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.settings.SettingsSwitch

/**
 * Calendars grouped by account: a switch per calendar (shown in Lịch or not) and the one new events go to.
 * Stateless; used by Cài đặt → Lịch và nhắc việc and by the account chip of the Lịch header.
 */
@Composable
fun CalendarAccounts(
    calendars: List<CalendarInfo>, hidden: Set<Long>, target: Long?,
    onShown: (Long, Boolean) -> Unit, onTarget: (Long) -> Unit, modifier: Modifier = Modifier,
) {
    val c = NoteriTheme.colors
    val effective = target ?: calendars.firstOrNull { it.writable && it.primary }?.id ?: calendars.firstOrNull { it.writable }?.id
    Column(modifier.fillMaxWidth()) {
        calendars.groupBy { it.account.ifBlank { it.accountType } }.forEach { (account, list) ->
            Text(account.ifBlank { stringResource(R.string.cal_account_device) }, style = NoteriTheme.type.label, color = c.ink2, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.m, bottom = Space.xs))
            list.forEach { cal ->
                Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).heightIn(min = Sizes.touch).clickable(enabled = cal.writable) { onTarget(cal.id) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(Space.m).background(Color(cal.color or OPAQUE), CircleShape))
                        Column(Modifier.weight(1f).padding(horizontal = Space.m)) {
                            Text(cal.name, style = NoteriTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val note = when {
                                !cal.writable -> R.string.cal_read_only
                                cal.id == effective -> R.string.cal_default_target
                                else -> null
                            }
                            if (note != null) Text(stringResource(note), style = NoteriTheme.type.caption, color = if (cal.id == effective) c.accent else c.ink2)
                        }
                    }
                    SettingsSwitch(cal.id !in hidden) { onShown(cal.id, it) }
                }
            }
        }
    }
}

private const val OPAQUE = 0xFF000000.toInt()
