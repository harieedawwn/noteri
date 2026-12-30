package vn.noteri.core.design.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/** Lays the content out [natural] wide and shows it [shown] wide: a real cover as a small picture of itself. */
fun Modifier.mini(natural: Dp, shown: Dp): Modifier = layout { m, _ ->
    val w = natural.roundToPx()
    val p = m.measure(Constraints(minWidth = w, maxWidth = w))
    val s = shown.toPx() / w
    layout((w * s).roundToInt(), (p.height * s).roundToInt()) {
        p.placeWithLayer(0, 0) { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f) }
    }
}
