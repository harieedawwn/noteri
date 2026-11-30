package vn.noteri.core.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme

/** Tap + long-press target that scales to 0.97 while pressed (DESIGN.md motion). Respects reduced motion. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressScale(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, role: Role? = null): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = NoteriTheme.reducedMotion
    val scale by animateFloatAsState(
        if (pressed && !reduced) Motion.PRESS_SCALE else 1f, Motion.standard(Motion.PRESS_MS), label = "press",
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(interactionSource = source, indication = null, role = role, onClick = onClick, onLongClick = onLongClick)
}
