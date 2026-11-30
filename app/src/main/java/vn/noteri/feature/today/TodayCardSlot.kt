package vn.noteri.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.withTimeoutOrNull
import vn.noteri.R
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.cardType
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.cards.CardEnv
import vn.noteri.feature.today.cards.CardRegistry
import kotlin.math.roundToInt

/**
 * A card. Long-press anywhere on it enters layout editing (the finger-up of that press is swallowed so the card
 * underneath does not also react). While editing: a drag grip (reorder by dropping), up/down buttons, remove,
 * and a shield that stops the card's own taps.
 */
@Composable
internal fun CardSlot(card: TodayCard, all: List<TodayCard>, editing: Boolean, env: CardEnv) {
    val spec = card.cardType()?.let { CardRegistry[it] } ?: return
    var height by remember { mutableIntStateOf(0) }
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    Box(
        Modifier.onSizeChanged { height = it.height }
            .graphicsLayer { translationY = drag; alpha = if (dragging) DRAG_ALPHA else 1f }
            .then(if (editing) Modifier else Modifier.longPressToEdit { env.vm.editing.value = true }),
    ) {
        spec.content(card, env)
        if (editing) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitEachGesture { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
            })
            val i = all.indexOfFirst { it.id == card.id }
            Row(Modifier.align(Alignment.TopEnd).padding(Space.s), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                Handle(NoteriIcons.Chevron, R.string.today_card_move_up, -90f, i > 0, Modifier) { env.vm.moveCard(card.id, -1) }
                Handle(NoteriIcons.Chevron, R.string.today_card_move_down, 90f, i < all.lastIndex, Modifier) { env.vm.moveCard(card.id, 1) }
                Handle(
                    NoteriIcons.More, R.string.today_card_drag, 90f, true,
                    Modifier.pointerInput(card.id, height) {
                        detectVerticalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = { env.vm.moveCardBy(card.id, dragSteps(drag, height)); drag = 0f; dragging = false },
                            onDragCancel = { drag = 0f; dragging = false },
                        ) { change, dy -> change.consume(); drag += dy }
                    },
                ) {}
                Handle(NoteriIcons.Close, R.string.today_card_remove, 0f, true, Modifier) { env.vm.removeCard(card.id) }
            }
        }
    }
}

/** Whole cards the user dragged by [dy] px, given the card is [height] px tall (rounded to the nearest slot). */
internal fun dragSteps(dy: Float, height: Int): Int = if (height <= 0) 0 else (dy / height).roundToInt()

/** Fires [onLong] after a long press without consuming the press; the lifting finger is then swallowed. */
private fun Modifier.longPressToEdit(onLong: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(PointerEventPass.Initial) }
        if (up == null && down.pressed) {
            onLong()
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.forEach { it.consume() }
                if (e.changes.none { it.pressed }) break
            }
        }
    }
}

@Composable
private fun Handle(icon: ImageVector, label: Int, rotate: Float, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val cd = stringResource(label)
    Box(
        modifier.size(Sizes.touchMin).graphicsLayer { alpha = if (enabled) 1f else 0.3f }.background(c.materialOpaque, CircleShape)
            .clickable(enabled = enabled, onClick = onClick).semantics { role = Role.Button; contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = c.ink, modifier = Modifier.size(Sizes.iconSmall).graphicsLayer { rotationZ = rotate }) }
}

private const val DRAG_ALPHA = 0.85f
