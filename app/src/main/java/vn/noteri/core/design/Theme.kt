package vn.noteri.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.font.FontFamily

/** App theme. Material 3 is only a base for system widgets; features read NoteriTheme.colors/type. */
@Composable
fun NoteriTheme(
    dark: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = false,
    family: FontFamily = GoogleSansFlex,
    accentSeed: androidx.compose.ui.graphics.Color? = null,
    look: ThemeLook? = null,
    content: @Composable () -> Unit,
) {
    val base = if (dark) DarkColors else LightColors
    val c = look?.colors ?: if (accentSeed == null) base else AccentPalette.apply(base, accentSeed)
    val m3 = if (c.isDark) {
        darkColorScheme(primary = c.accent, onPrimary = c.onAccent, background = c.bg, surface = c.surface,
            onBackground = c.ink, onSurface = c.ink, surfaceVariant = c.surface2, outline = c.line, error = c.danger)
    } else {
        lightColorScheme(primary = c.accent, onPrimary = c.onAccent, background = c.bg, surface = c.surface,
            onBackground = c.ink, onSurface = c.ink, surfaceVariant = c.surface2, outline = c.line, error = c.danger)
    }
    CompositionLocalProvider(
        LocalNoteriColors provides c,
        LocalNoteriType provides noteriType(family),
        LocalReducedMotion provides reducedMotion,
        LocalDeskBonus provides (look?.bonus ?: DeskBonus.None),
    ) {
        MaterialTheme(colorScheme = m3, content = content)
    }
}

object NoteriTheme {
    val colors: NoteriColors
        @Composable @ReadOnlyComposable get() = LocalNoteriColors.current
    val type: NoteriType
        @Composable @ReadOnlyComposable get() = LocalNoteriType.current
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}
