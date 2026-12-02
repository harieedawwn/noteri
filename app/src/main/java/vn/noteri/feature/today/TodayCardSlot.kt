package vn.noteri.feature.today

import androidx.compose.runtime.Composable
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.cardType
import vn.noteri.feature.today.cards.CardEnv
import vn.noteri.feature.today.cards.CardRegistry
import kotlin.math.roundToInt

/** A card. The layout edit mode (arrows / drag / remove overlay) is gone; the Hôm nay tab is replaced by the Lịch tab in P19. */
@Composable
internal fun CardSlot(card: TodayCard, env: CardEnv) {
    val spec = card.cardType()?.let { CardRegistry[it] } ?: return
    spec.content(card, env)
}

/** Whole cards the user dragged by [dy] px, given the card is [height] px tall (rounded to the nearest slot). */
internal fun dragSteps(dy: Float, height: Int): Int = if (height <= 0) 0 else (dy / height).roundToInt()
