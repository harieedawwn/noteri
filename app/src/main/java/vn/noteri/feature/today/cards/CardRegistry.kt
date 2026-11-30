package vn.noteri.feature.today.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import vn.noteri.R
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.TodayCard
import vn.noteri.feature.today.TodayViewModel

/** Everything a card may read or call. */
class CardEnv(val vm: TodayViewModel, val requestCalendar: () -> Unit, val onAddEvent: () -> Unit)

/** How to open a notebook from a card (provided by the nav host). */
val LocalOpenDoc = staticCompositionLocalOf<(String) -> Unit> { {} }

class CardSpec(val titleRes: Int, val content: @Composable (TodayCard, CardEnv) -> Unit)

/** New card type = one file + one line here (and a [CardType] entry). */
val CardRegistry: Map<CardType, CardSpec> = mapOf(
    CardType.AGENDA to CardSpec(R.string.today_card_agenda) { _, e -> AgendaCard(e) },
    CardType.TODO to CardSpec(R.string.today_card_todo) { _, e -> TodoCard(e) },
    CardType.QUICK_NOTE to CardSpec(R.string.today_card_quick_note) { c, e -> QuickNoteCard(c, e) },
    CardType.COUNTDOWN to CardSpec(R.string.today_card_countdown) { c, e -> CountdownCard(c, e) },
    CardType.MONTH to CardSpec(R.string.today_card_month) { _, e -> MonthCard(e) },
    CardType.RECENT to CardSpec(R.string.today_card_recent) { _, e -> RecentDocCard(e) },
)
