package vn.noteri.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import vn.noteri.core.design.Motion
import vn.noteri.core.design.SettingsMotion
import kotlin.math.hypot

/** A theme change in flight (shown once the new colours have arrived): the previous background colour is shown outside a circle that grows from [origin]. */
data class Reveal(val origin: Offset, val old: Color, val id: Int)

/**
 * Circular reveal of the new theme from the tap point: the old background colour veils the screen and the circle
 * of new theme expands over it. Transform/alpha-free (one clipped rect), 460ms, skipped with reduced motion.
 */
@Composable
fun ThemeReveal(reveal: Reveal?, current: Color, onDone: () -> Unit) {
    if (reveal == null) return
    val ready = current != reveal.old
    val progress = androidx.compose.runtime.remember(reveal.id) { Animatable(0f) }
    LaunchedEffect(reveal.id, ready) {
        if (!ready) { delay(SettingsMotion.REVEAL_WAIT_MS.toLong()); onDone(); return@LaunchedEffect }
        progress.snapTo(0f)
        progress.animateTo(1f, Motion.emphasized(SettingsMotion.REVEAL_MS))
        onDone()
    }
    if (ready) Canvas(Modifier.fillMaxSize()) {
        val far = maxOf(
            hypot(reveal.origin.x, reveal.origin.y), hypot(size.width - reveal.origin.x, reveal.origin.y),
            hypot(reveal.origin.x, size.height - reveal.origin.y), hypot(size.width - reveal.origin.x, size.height - reveal.origin.y),
        )
        val hole = Path().apply { addOval(androidx.compose.ui.geometry.Rect(reveal.origin, far * progress.value)) }
        clipPath(hole, ClipOp.Difference) { drawRect(reveal.old) }
    }
}
