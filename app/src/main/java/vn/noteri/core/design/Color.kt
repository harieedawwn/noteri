package vn.noteri.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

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
    val highlighter: Color,
    val tape: Color,
    val paper: Color,
    val paperLine: Color,
    val marginLine: Color,
    val danger: Color,
    val stickyNote: Color,
    val onStickyNote: Color,
    val isDark: Boolean,
)

private val Ink = Color(0xFF1E2433)

val LightColors = NoteriColors(
    bg = Color(0xFFFBF7F0),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF2ECE2),
    ink = Ink,
    ink2 = Color(0xFF5B6170),
    line = Ink.copy(alpha = 0.10f),
    accent = Color(0xFF2F4FD0),
    onAccent = Color(0xFFFFFFFF),
    highlighter = Color(0xFFFFE066),
    tape = Color(0xFFFFE066).copy(alpha = 0.55f),
    paper = Color(0xFFFFFEFB),
    paperLine = Color(0xFF2F4FD0).copy(alpha = 0.13f),
    marginLine = Color(0xFFC2412D).copy(alpha = 0.35f),
    danger = Color(0xFFC2412D),
    stickyNote = Color(0xFFFFF1A8),
    onStickyNote = Color(0xFF3A3214),
    isDark = false,
)

val DarkColors = NoteriColors(
    bg = Color(0xFF14161B),
    surface = Color(0xFF1C1F26),
    surface2 = Color(0xFF252933),
    ink = Color(0xFFECE7DF),
    ink2 = Color(0xFFA5A9B4),
    line = Color.White.copy(alpha = 0.10f),
    accent = Color(0xFF8EA4FF),
    onAccent = Color(0xFF10162E),
    highlighter = Color(0xFFE7C74A),
    tape = Color(0xFFE7C74A).copy(alpha = 0.35f),
    paper = Color(0xFF22252C),
    paperLine = Color(0xFF8EA4FF).copy(alpha = 0.16f),
    marginLine = Color(0xFFE0806B).copy(alpha = 0.35f),
    danger = Color(0xFFFF8A73),
    stickyNote = Color(0xFF5A5126),
    onStickyNote = Color(0xFFF6EBC0),
    isDark = true,
)

/** Cover colours the user picks for notebooks and folders (DESIGN.md). Label paper stays light in both themes. */
object CoverColors {
    val all = listOf(
        Color(0xFF3E5BA9), Color(0xFFE07A5F), Color(0xFF7FA889), Color(0xFFE9C46A),
        Color(0xFF9C89C9), Color(0xFF5FA8A0), Color(0xFFD98BA0), Color(0xFF2E3440),
    )
    val label = Color(0xFFFBF7F0)
    val labelInk = Ink
}

/** Default ink colours for pens. */
object InkColors {
    val all = listOf(
        Color(0xFF24389C), Color(0xFF1E2433), Color(0xFFC2412D), Color(0xFF2E7D5B), Color(0xFF7A4BC2),
    )
}

val LocalNoteriColors = staticCompositionLocalOf { LightColors }
