package vn.noteri.widget

import androidx.compose.ui.graphics.Color
import vn.noteri.core.design.DarkColors
import vn.noteri.core.design.LightColors
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.feature.settings.AppPrefs

/** Day/night colour pairs a style resolves to. Shared by the Glance widgets and the config screen's Compose preview. */
data class WidgetPalette(
    val bgDay: Color, val bgNight: Color,
    val textDay: Color, val textNight: Color,
    val text2Day: Color, val text2Night: Color,
    val accentDay: Color, val accentNight: Color,
    val lineDay: Color, val lineNight: Color,
) {
    fun bg(dark: Boolean) = if (dark) bgNight else bgDay
    fun text(dark: Boolean) = if (dark) textNight else textDay
    fun text2(dark: Boolean) = if (dark) text2Night else text2Day
    fun accent(dark: Boolean) = if (dark) accentNight else accentDay
    fun line(dark: Boolean) = if (dark) lineNight else lineDay

    companion object {
        private val paper = PaperColors.cream

        /** [bgOpacity] only changes the background alpha; text colours stay fully opaque. */
        fun of(style: WidgetStyle, prefs: AppPrefs? = null): WidgetPalette {
            val a = style.bgOpacity / 100f
            // The app's current Look (P23) and Dịu tone: day colours from its light tone, night colours from its dark/dim one.
            val l = prefs?.let { Palettes.look(Tone.Light, it.palette, it.hue, it.strength, vn.noteri.core.design.DeskLevel.of(it.desk)).colors } ?: LightColors
            val d = prefs?.let { Palettes.look(if (it.dim) Tone.Dim else Tone.Dark, it.palette, it.hue, it.strength, vn.noteri.core.design.DeskLevel.of(it.desk)).colors } ?: DarkColors
            val accent = style.accent?.let { Color(it) }
            fun mk(bgDay: Color, bgNight: Color, textDay: Color, textNight: Color, line: Color = l.line, lineN: Color = d.line) = WidgetPalette(
                bgDay.copy(alpha = bgDay.alpha * a), bgNight.copy(alpha = bgNight.alpha * a), textDay, textNight,
                if (textDay == l.ink) l.ink2 else textDay.copy(alpha = 0.7f), if (textNight == d.ink) d.ink2 else textNight.copy(alpha = 0.7f),
                accent ?: l.accent, accent ?: d.accent, line, lineN,
            )
            return when (style.bg) {
                WidgetBg.PAPER -> mk(paper, paper, l.ink, l.ink)
                WidgetBg.DARK -> mk(d.surface, d.surface, d.ink, d.ink, d.line, d.line)
                WidgetBg.TRANSPARENT -> mk(Color.Transparent, Color.Transparent, l.ink, d.ink)
                WidgetBg.SYSTEM -> mk(l.surface, d.surface, l.ink, d.ink)
            }
        }
    }
}
