package vn.noteri.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/** Giao diện > Nền: plain colour, or the ink wash at two strengths. Stored by [ordinal]. */
enum class DeskLevel {
    Flat, Soft, Strong;

    companion object { fun of(code: Int) = entries[code.coerceIn(0, entries.lastIndex)] }
}

/**
 * The two pigments of the wash behind the app's screens, alpha included. Like real ink on wet paper, the dense pigment
 * ([core]) stays near the drop and a lighter one of a neighbouring hue ([edge]) travels to the drying line.
 */
@Immutable
data class DeskInk(val edge: Color, val core: Color) {
    /** [bg] under this ink at mask values [e], [c] (0..1). */
    fun over(bg: Color, e: Float, c: Float): Color =
        core.copy(alpha = core.alpha * c).compositeOver(edge.copy(alpha = edge.alpha * e).compositeOver(bg))

    /** The colours furthest from [bg] that the wash can reach: text must read on these too. */
    fun extremes(bg: Color): List<Color> = PEAKS.map { (e, c) -> over(bg, e, c) }

    companion object {
        /** Corners of the (edge, core) values that occur in `desk_ink.webp`. */
        private val PEAKS = listOf(1f to 0f, 1f to 0.68f, 0.86f to 1f)
        /** Below this chroma an accent counts as grey and its ink is muted in the same proportion. */
        private const val FULL_CHROMA = 0.12f
        /** How far the travelling pigment turns, and how far the dense one leans the other way. */
        private const val TURN_MAX = 48f
        private const val TURN_SHARE = 0.7f
        private const val LEAN = 8f

        fun of(accent: Color, tone: Tone, level: DeskLevel): DeskInk? {
            if (level == DeskLevel.Flat) return null
            val r = recipe(tone); val strong = level == DeskLevel.Strong
            val a = Oklch.of(accent); val mute = min(1f, a.c / FULL_CHROMA)
            val turn = turn(a.h)
            return DeskInk(
                Oklch(r.edgeL, r.edgeC * mute, a.h + turn).toColor().copy(alpha = if (strong) r.edgeStrong else r.edgeSoft),
                Oklch(r.coreL, r.coreC * mute, a.h - sign(turn) * LEAN).toColor().copy(alpha = if (strong) r.coreStrong else r.coreSoft),
            )
        }

        /** Towards the nearest light pigment: turquoise for the cool half of the wheel, yellow for the warm half. */
        internal fun turn(hue: Float): Float {
            val h = (hue % 360f + 360f) % 360f
            val target = if (h > 105f && h < 315f) 200f else 105f
            val d = (target - h + 540f) % 360f - 180f
            return sign(d) * min(TURN_MAX, abs(d) * TURN_SHARE)
        }

        private class Recipe(
            val coreL: Float, val coreC: Float, val edgeL: Float, val edgeC: Float,
            val edgeSoft: Float, val coreSoft: Float, val edgeStrong: Float, val coreStrong: Float,
        )

        private fun recipe(tone: Tone) = when (tone) {
            Tone.Light -> Recipe(0.57f, 0.175f, 0.80f, 0.105f, 0.32f, 0.25f, 0.54f, 0.38f)
            Tone.Dim -> Recipe(0.36f, 0.13f, 0.56f, 0.095f, 0.32f, 0.27f, 0.54f, 0.44f)
            Tone.Dark -> Recipe(0.44f, 0.18f, 0.52f, 0.10f, 0.21f, 0.18f, 0.36f, 0.31f)
        }
    }
}

/**
 * Colours for screens that stand on the wash: secondary text keeps the contrast it has on the plain desk, coloured text stays readable,
 * and the grey of fields and tracks leans towards the ink (a warm grey looks dirty on a blue wash).
 */
fun NoteriColors.on(ink: DeskInk?): NoteriColors {
    if (ink == null) return this
    val grounds = ink.extremes(bg)
    val keep = AccentPalette.contrast(ink2, bg)
    val accentFit = AccentPalette.fit(accent, grounds, isDark)
    val grey = Oklch.of(surface2)
    return copy(
        surface2 = Oklch(grey.l, max(grey.c, FIELD_CHROMA), Oklch.of(accent).h).toColor(),
        ink2 = AccentPalette.fit(ink2, grounds, isDark, keep).let { if (isDark && it.luminance() > this.ink.luminance()) this.ink else it },
        accent = accentFit, onAccent = if (accentFit == accent) onAccent else AccentPalette.onColor(accentFit),
        danger = AccentPalette.fit(danger, grounds, isDark),
    )
}

private const val FIELD_CHROMA = 0.012f

/** The ink of the current look; null = plain desk. */
val LocalDeskInk = staticCompositionLocalOf<DeskInk?> { null }
