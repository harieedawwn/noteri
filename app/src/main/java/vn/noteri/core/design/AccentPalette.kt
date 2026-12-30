package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Accent colour choices of Settings > Giao diện. A seed (preset or custom) is turned into an accent + "on accent" pair
 * whose contrast against the page background and card surface is ≥ [MIN_CONTRAST] in the current theme.
 */
object AccentPalette {
    const val MIN_CONTRAST = 4.5f
    private val darkText = Color(0xFF16181D)

    /** Index 0 = the theme's own blue (no override); 1..5 are derived from these seeds. */
    val presets: List<Color> = listOf(
        SignatureBlue, Color(0xFF1E7A74), Color(0xFF3F7F3A), Color(0xFFB4561F), Color(0xFFB8365F), Color(0xFF7448C2),
    )
    const val CUSTOM_INDEX = 6

    /** Accent for [seed] on [base] colours (light or dark). */
    fun apply(base: NoteriColors, seed: Color): NoteriColors {
        val accent = fit(seed, listOf(base.bg, base.surface), base.isDark)
        return base.copy(accent = accent, onAccent = onColor(accent))
    }

    /** Moves [seed]'s lightness (lighter when [dark], else darker) until it reads at [min] on every colour of [against]. */
    fun fit(seed: Color, against: List<Color>, dark: Boolean, min: Float = MIN_CONTRAST): Color {
        var c = seed
        var steps = 0
        while (against.any { contrast(c, it) < min } && steps++ < 60) c = shift(c, if (dark) 0.02f else -0.02f)
        return c
    }

    /** White or the near-black ink, whichever reads better on [fill]. */
    fun onColor(fill: Color): Color = if (contrast(Color.White, fill) >= contrast(darkText, fill)) Color.White else darkText

    fun contrast(a: Color, b: Color): Float {
        val la = a.compositeOver(Color.White).luminance(); val lb = b.compositeOver(Color.White).luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    private fun Color.compositeOver(bg: Color): Color {
        val a = alpha
        return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a))
    }

    /** Moves HSL lightness by [dl], keeping hue and saturation. */
    internal fun shift(c: Color, dl: Float): Color {
        val mx = max(c.red, max(c.green, c.blue)); val mn = min(c.red, min(c.green, c.blue))
        val l = (mx + mn) / 2
        val d = mx - mn
        val s = if (d == 0f) 0f else d / (1 - abs(2 * l - 1))
        val h = when {
            d == 0f -> 0f
            mx == c.red -> 60f * (((c.green - c.blue) / d + 6) % 6)
            mx == c.green -> 60f * ((c.blue - c.red) / d + 2)
            else -> 60f * ((c.red - c.green) / d + 4)
        }
        val nl = (l + dl).coerceIn(0f, 1f)
        val q = (1 - abs(2 * nl - 1)) * s
        val x = q * (1 - abs((h / 60f) % 2 - 1))
        val m = nl - q / 2
        val (r, g, b) = when ((h / 60f).toInt()) {
            0 -> Triple(q, x, 0f); 1 -> Triple(x, q, 0f); 2 -> Triple(0f, q, x)
            3 -> Triple(0f, x, q); 4 -> Triple(x, 0f, q); else -> Triple(q, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }
}
