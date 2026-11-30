package vn.noteri.feature.today.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.today.DateDialog
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.shortVi
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Title + date + big number of days left. Tap to edit. */
@Composable
fun CountdownCard(card: TodayCard, env: CardEnv) {
    val c = NoteriTheme.colors
    val target = card.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    val days = ChronoUnit.DAYS.between(LocalDate.now(), target)
    var editing by remember { mutableStateOf(false) }
    val title = card.text.ifBlank { stringResource(R.string.today_countdown_default) }
    Column(Modifier.fillMaxWidth().heightIn(min = MIN_HEIGHT).background(c.surface, Shapes.card).clickable { editing = true }.padding(Space.l)) {
        Text(title, style = NoteriTheme.type.headline, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            if (days == 0L) stringResource(R.string.today_countdown_today) else kotlin.math.abs(days).toString(),
            style = NoteriTheme.type.number, color = c.accent, maxLines = 1, modifier = Modifier.padding(top = Space.s),
        )
        if (days != 0L) Text(stringResource(if (days > 0) R.string.today_countdown_days else R.string.today_countdown_past), style = NoteriTheme.type.label, color = c.ink2)
        Text(target.shortVi(), style = NoteriTheme.type.caption, color = c.ink2, modifier = Modifier.padding(top = Space.xs))
    }
    if (editing) CountdownEditor(card, target, env) { editing = false }
}


@Composable
private fun CountdownEditor(card: TodayCard, target: LocalDate, env: CardEnv, onClose: () -> Unit) {
    var title by remember { mutableStateOf(card.text) }
    var date by remember { mutableStateOf(target) }
    var pickDate by remember { mutableStateOf(false) }
    NoteriSheet(onClose, stringResource(R.string.today_card_countdown)) {
        TodayField(title, { title = it }, stringResource(R.string.today_countdown_title_hint))
        TextAction("${stringResource(R.string.today_countdown_date)}: ${date.shortVi()}", { pickDate = true })
        TextAction(stringResource(R.string.save), { env.vm.updateCard(card.copy(text = title.trim(), date = date.toString())); onClose() })
    }
    if (pickDate) DateDialog(date, { date = it; pickDate = false }, { pickDate = false })
}
private val MIN_HEIGHT = 132.dp
