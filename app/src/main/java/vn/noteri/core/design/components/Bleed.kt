package vn.noteri.core.design.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth

/** Lets a child stretch past its parent's horizontal content padding by [by] on both sides (edge-to-edge shelves). */
fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx() * 2
    val p = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra, minWidth = constraints.minWidth + extra))
    layout(constraints.constrainWidth(p.width - extra), p.height) { p.place(-extra / 2, 0) }
}
