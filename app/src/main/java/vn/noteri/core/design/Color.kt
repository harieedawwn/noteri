package vn.noteri.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Semantic colours from docs/DESIGN.md. Read through NoteriTheme.colors, never use hex in features. */
@Immutable
data class NoteriColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val ink2: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    /** Translucent fill for floating chrome (tab bar, "+", tool dock, dialogs) drawn over a blur. */
    val material: Color,
    /** Opaque fallback when blur is unavailable (< Android 12) or "Giảm hiệu ứng" is on. */
    val materialOpaque: Color,
    val materialBorder: Color,
    val danger: Color,
    val isDark: Boolean,
)

private val Ink = Color(0xFF16181D)

/** Noteri blue: ink still wet in the bottle, OKLCH 0.42 0.19 268. Deeper than a link blue, not yet violet. */
val SignatureBlue = Color(0xFF243BB2)

val LightColors = NoteriColors(
    bg = Color(0xFFF7F5F0),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEDEAE4),
    ink = Ink,
    ink2 = Color(0xFF60646D),
    line = Ink.copy(alpha = 0.08f),
    accent = SignatureBlue,
    onAccent = Color(0xFFFFFFFF),
    material = Color.White.copy(alpha = 0.74f),
    materialOpaque = Color(0xFFF1EEE8),
    materialBorder = Ink.copy(alpha = 0.06f),
    danger = Color(0xFFB93B28),
    isDark = false,
)

val DarkColors = NoteriColors(
    bg = Color(0xFF0D0E11),
    surface = Color(0xFF17191E),
    surface2 = Color(0xFF22242A),
    ink = Color(0xFFF2F0EC),
    ink2 = Color(0xFF9A9DA6),
    line = Color.White.copy(alpha = 0.08f),
    accent = Color(0xFF93B0FE),
    onAccent = Color(0xFF0E1430),
    material = Color(0xFF1E2026).copy(alpha = 0.72f),
    materialOpaque = Color(0xFF1E2026),
    materialBorder = Color.White.copy(alpha = 0.08f),
    danger = Color(0xFFFF8A73),
    isDark = true,
)

/** Paper colours for pages (DESIGN.md). Pages keep these in dark mode: they are paper, not UI. */
object PaperColors {
    val white = Color(0xFFFFFFFF)
    val cream = Color(0xFFFBF3DC)
    val pink = Color(0xFFFBE3DA)
    val blue = Color(0xFFE3ECF8)
    val mint = Color(0xFFE2F1E6)
    val yellow = Color(0xFFFFF4C2)
    /** Dark board (legacy #2B2B2B): lines and dots switch to light ink, see [isDark]. */
    val board = Color(0xFF2B2B2B)
    val all = listOf(white, cream, pink, blue, mint, yellow, board)
    val boardLine = Color.White.copy(alpha = 0.16f)
    val boardGrid = Color.White.copy(alpha = 0.12f)
    fun isDark(colorIndex: Int) = all[colorIndex.coerceIn(0, all.lastIndex)] == board
    fun line(colorIndex: Int) = if (isDark(colorIndex)) boardLine else lineInk
    fun grid(colorIndex: Int) = if (isDark(colorIndex)) boardGrid else gridInk
    val lineInk = Color(0xFF2F4FD0).copy(alpha = 0.16f)
    val gridInk = Ink.copy(alpha = 0.09f)
}

/** Folder pocket colours: front + darker back panel (DESIGN.md). */
@Immutable
data class FolderColor(val front: Color, val back: Color)

object FolderColors {
    val all = listOf(
        FolderColor(Color(0xFFC8643F), Color(0xFF9A4A2C)),
        FolderColor(Color(0xFF3E8E8A), Color(0xFF2B6A67)),
        FolderColor(Color(0xFF6B5BB5), Color(0xFF4E4291)),
        FolderColor(Color(0xFF7C9A4A), Color(0xFF5F7234)),
        FolderColor(Color(0xFF8A5A3C), Color(0xFF6A4329)),
        FolderColor(Color(0xFFC49A55), Color(0xFF9C7838)),
        FolderColor(Color(0xFF4A5568), Color(0xFF323A48)),
        FolderColor(Color(0xFFC2577A), Color(0xFF97405D)),
    )

    /** Hues × tones offered by "Màu khác" (tone-major, 10 hues each); all keep white folder text readable. */
    val customs: List<Color> = listOf(0.34f, 0.44f, 0.54f).flatMap { l -> (0 until 10).map { h -> Color.hsl(h * 36f, 0.5f, l) } }

    /** A stored folder colour: a preset index, or an opaque ARGB picked under "Màu khác" (always negative). */
    fun of(code: Int): FolderColor = when {
        code in all.indices -> all[code]
        isCustom(code) -> Color(code).let { FolderColor(it, lerp(it, Color.Black, CUSTOM_BACK_DARKEN)) }
        else -> all[code.coerceIn(0, all.lastIndex)]
    }

    fun isCustom(code: Int) = code !in all.indices && (code ushr 24) == 0xFF

    private const val CUSTOM_BACK_DARKEN = 0.25f
}

/** Colours a user can give a calendar day (folder fronts + soft tints). */
object DayColors {
    val all = FolderColors.all.map { it.front } +
        listOf(Color(0xFFE8B4B8), Color(0xFFD9CCF2), Color(0xFFCDE6D3), Color(0xFFF6DFA4))
}

/** Readable text colour on a [DayColors] fill (fixed: the fill does not change with the theme). */
fun onDayColor(fill: Color): Color = if (fill.luminance() > 0.55f) Color(0xFF16181D) else Color.White

/** Default ink colours for pens; highlighter is drawn with multiply at 55%. */
object InkColors {
    val all = listOf(
        Color(0xFF1E2433), Color(0xFF24389C), Color(0xFFC2412D), Color(0xFF2E7D5B), Color(0xFF7A4BC2),
    )
    val highlighter = Color(0xFFFFD640)
}

val LocalNoteriColors = staticCompositionLocalOf { LightColors }
