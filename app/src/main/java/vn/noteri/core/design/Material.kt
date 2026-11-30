package vn.noteri.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.Composable

/**
 * Floating chrome surface (tab bar, "+", tool dock, dialogs).
 * A real backdrop blur is not cheap in Compose (no backdrop capture without an extra offscreen pass over the
 * whole content), so v1 uses the DESIGN.md opaque-ish fallback on every API level: translucent `material` tint
 * over content + 1px `materialBorder` (+ soft shadow in light mode only). Swap the body of this function if a
 * backdrop blur is added later; call sites do not change.
 */
@Composable
fun Modifier.material(shape: Shape): Modifier {
    val c = NoteriTheme.colors
    val base = if (c.isDark) this else this.shadow(Sizes.shadow, shape, clip = false, ambientColor = c.ink, spotColor = c.ink)
    return base
        .background(c.materialOpaque, shape)
        .background(c.material, shape)
        .border(Sizes.hairline, c.materialBorder, shape)
}
