package vn.noteri.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Light "bonus" drawn on the desk (screen background) behind cards, never behind text blocks (docs/spec/v3/settings-themes.md). */
enum class DeskBonus { None, Dots, Grid, Linen, Hatch, Waves, Light }

/** Light, Dịu (soft grey) or dark surface family; "Theo máy" resolves to Light or Dark before reaching here. */
enum class Tone { Light, Dim, Dark }

/** One palette: accent hue, how strongly the desk is tinted by it (0..1) and the bonus pattern. */
@Immutable
data class PaletteSpec(val hue: Float, val tint: Float, val bonus: DeskBonus)

/** What the app shell needs: the colours plus the desk pattern. */
@Immutable
data class ThemeLook(val colors: NoteriColors, val bonus: DeskBonus, val tone: Tone)

val LocalDeskBonus = staticCompositionLocalOf { DeskBonus.None }

/**
 * 12 palettes (+ the pure-hue "Màu thuần" slot) × 3 tones. Every colour pair used for text is generated to read at
 * [AccentPalette.MIN_CONTRAST] (unit test P23ThemeTest walks all combinations and the hue/strength slider extremes).
 */
object Palettes {
    const val COUNT = 12
    /** Index of the pure-hue slot (hue + strength sliders, no bonus). */
    const val PURE = 12
    /** Strongest desk tint a pure hue can reach at strength 1. */
    private const val PURE_TINT_MAX = 0.32f
    const val BONUS_ALPHA = 0.07f

    val all: List<PaletteSpec> = listOf(
        PaletteSpec(229f, 0.00f, DeskBonus.Light), PaletteSpec(175f, 0.30f, DeskBonus.Dots), PaletteSpec(135f, 0.28f, DeskBonus.Grid),
        PaletteSpec(22f, 0.32f, DeskBonus.Linen), PaletteSpec(345f, 0.32f, DeskBonus.Hatch), PaletteSpec(265f, 0.30f, DeskBonus.Waves),
        PaletteSpec(42f, 0.34f, DeskBonus.Dots), PaletteSpec(200f, 0.30f, DeskBonus.Grid), PaletteSpec(8f, 0.30f, DeskBonus.Light),
        PaletteSpec(78f, 0.28f, DeskBonus.Linen), PaletteSpec(215f, 0.12f, DeskBonus.Hatch), PaletteSpec(300f, 0.26f, DeskBonus.Waves),
    )

    fun spec(palette: Int, hue: Float, strength: Float): PaletteSpec =
        if (palette == PURE) PaletteSpec(hue, strength.coerceIn(0f, 1f) * PURE_TINT_MAX, DeskBonus.None) else all[palette.coerceIn(0, COUNT - 1)]

    fun look(tone: Tone, palette: Int, hue: Float = 220f, strength: Float = 0.5f): ThemeLook =
        ThemeLook(colors(tone, spec(palette, hue, strength), plainDefault = palette == 0), spec(palette, hue, strength).bonus, tone)

    /** The default palette keeps the original Sáng / Tối colours exactly; Dịu and every other palette are generated. */
    fun colors(tone: Tone, s: PaletteSpec, plainDefault: Boolean = false): NoteriColors {
        if (plainDefault && tone == Tone.Light) return LightColors
        if (plainDefault && tone == Tone.Dark) return DarkColors
        val dark = tone != Tone.Light
        val h = s.hue
        val t = s.tint
        val bg: Color; val surface: Color; val surface2: Color; val ink: Color; val ink2: Color; val opaque: Color
        when (tone) {
            Tone.Light -> {
                bg = hsl(h, t, 0.955f); surface = hsl(h, t * 0.25f, 0.995f); surface2 = hsl(h, t * 1.1f, 0.915f)
                ink = hsl(h, 0.20f, 0.09f); ink2 = hsl(h, 0.08f, 0.35f); opaque = hsl(h, t, 0.935f)
            }
            Tone.Dim -> {
                bg = hsl(h, t * 0.25f + 0.04f, 0.25f); surface = hsl(h, t * 0.22f + 0.04f, 0.31f); surface2 = hsl(h, t * 0.22f + 0.04f, 0.35f)
                ink = hsl(h, 0.12f, 0.94f); ink2 = hsl(h, 0.08f, 0.88f); opaque = hsl(h, t * 0.22f + 0.04f, 0.285f)
            }
            Tone.Dark -> {
                bg = hsl(h, t * 0.5f + 0.06f, 0.06f); surface = hsl(h, t * 0.45f + 0.06f, 0.095f); surface2 = hsl(h, t * 0.45f + 0.06f, 0.14f)
                ink = hsl(h, 0.12f, 0.94f); ink2 = hsl(h, 0.08f, 0.68f); opaque = hsl(h, t * 0.45f + 0.06f, 0.115f)
            }
        }
        val against = listOf(bg, surface, surface2)
        // Hue-dependent luminance (yellow is bright at the same HSL lightness): nudge text colours until they read everywhere.
        val ink2Fit = AccentPalette.fit(ink2, against + opaque, dark)
        val inkFit = AccentPalette.fit(ink, against, dark)
        val accent = AccentPalette.fit(hsl(h, if (dark) 0.85f else 0.62f, if (dark) 0.74f else 0.46f), against, dark)
        val danger = AccentPalette.fit(hsl(8f, if (dark) 0.95f else 0.62f, if (dark) 0.72f else 0.48f), against, dark)
        return NoteriColors(
            bg = bg, surface = surface, surface2 = surface2, ink = inkFit, ink2 = ink2Fit, line = inkFit.copy(alpha = 0.08f),
            accent = accent, onAccent = AccentPalette.onColor(accent),
            material = (if (dark) opaque else Color.White).copy(alpha = if (dark) 0.72f else 0.74f), materialOpaque = opaque,
            materialBorder = inkFit.copy(alpha = if (dark) 0.08f else 0.06f), danger = danger, isDark = dark,
        )
    }

    /** HSL → Color (h 0..360, s and l 0..1). */
    fun hsl(h: Float, s: Float, l: Float): Color {
        val hh = ((h % 360f) + 360f) % 360f
        val q = (1f - kotlin.math.abs(2f * l - 1f)) * s.coerceIn(0f, 1f)
        val x = q * (1f - kotlin.math.abs((hh / 60f) % 2f - 1f))
        val m = l - q / 2f
        val (r, g, b) = when ((hh / 60f).toInt()) {
            0 -> Triple(q, x, 0f); 1 -> Triple(x, q, 0f); 2 -> Triple(0f, q, x)
            3 -> Triple(0f, x, q); 4 -> Triple(x, 0f, q); else -> Triple(q, 0f, x)
        }
        return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
    }
}
