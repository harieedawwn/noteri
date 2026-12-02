package vn.noteri

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.settings.ThemeRepository
import vn.noteri.core.design.AccentPalette
import vn.noteri.core.design.NoteriColors
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.feature.settings.AppMode
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.settings.SettingsIndex
import vn.noteri.feature.settings.ThemeMode

/** P23: every palette in every tone keeps readable text, the hue slider never breaks that, and mode / search plumbing is right. */
class P23ThemeTest {
    private fun over(top: Color, bg: Color) = Color(top.red * top.alpha + bg.red * (1 - top.alpha), top.green * top.alpha + bg.green * (1 - top.alpha),
        top.blue * top.alpha + bg.blue * (1 - top.alpha))

    private fun check(label: String, c: NoteriColors) {
        val grounds = listOf("bg" to c.bg, "surface" to c.surface, "surface2" to c.surface2)
        for ((n, g) in grounds) {
            for ((t, fg) in listOf("ink" to c.ink, "ink2" to c.ink2, "accent" to c.accent, "danger" to c.danger)) {
                val r = AccentPalette.contrast(fg, g)
                assertTrue("$label: $t on $n = $r", r >= AccentPalette.MIN_CONTRAST)
            }
        }
        val r = AccentPalette.contrast(c.onAccent, c.accent)
        assertTrue("$label: onAccent = $r", r >= AccentPalette.MIN_CONTRAST)
        // Text sitting on the desk bonus (worst case: the pattern drawn in full ink colour at its maximum alpha).
        val patterned = over(c.ink.copy(alpha = Palettes.BONUS_ALPHA), c.bg)
        val rb = AccentPalette.contrast(c.ink2, patterned)
        assertTrue("$label: ink2 on bonus = $rb", rb >= AccentPalette.MIN_CONTRAST)
    }

    @Test fun everyPaletteInEveryTonePassesContrast() {
        for (tone in Tone.entries) for (i in 0 until Palettes.COUNT) check("palette $i $tone", Palettes.look(tone, i).colors)
    }

    @Test fun pureHueSliderExtremesPassContrast() {
        for (tone in Tone.entries) for (h in 0..360 step 15) for (s in listOf(0f, 0.25f, 0.5f, 0.75f, 1f))
            check("hue $h strength $s $tone", Palettes.look(tone, Palettes.PURE, h.toFloat(), s).colors)
    }

    @Test fun bonusStaysFaint() {
        assertTrue(Palettes.BONUS_ALPHA <= 0.08f)
    }

    @Test fun dimIsBetweenLightAndDark() {
        val l = Palettes.look(Tone.Light, 0).colors.bg.red
        val d = Palettes.look(Tone.Dim, 0).colors.bg.red
        val k = Palettes.look(Tone.Dark, 0).colors.bg.red
        assertTrue(l > d && d > k)
        assertEquals(0.25f, Palettes.look(Tone.Dim, 0).colors.bg.let { (it.red + it.green + it.blue) / 3 }, 0.04f)
    }

    @Test fun defaultPaletteKeepsTheOriginalColours() {
        assertEquals(vn.noteri.core.design.LightColors, Palettes.look(Tone.Light, 0).colors)
        assertEquals(vn.noteri.core.design.DarkColors, Palettes.look(Tone.Dark, 0).colors)
    }

    @Test fun modeMapsToToneAndBack() {
        val p = AppPrefs(theme = ThemeMode.Dark, dim = true)
        assertEquals(AppMode.Dim, p.mode)
        assertEquals(Tone.Dim, ThemeRepository.tone(p, systemDark = false))
        assertEquals(Tone.Dark, ThemeRepository.tone(AppPrefs(theme = ThemeMode.System), systemDark = true))
        assertEquals(Tone.Light, ThemeRepository.tone(AppPrefs(theme = ThemeMode.System), systemDark = false))
        assertEquals(AppMode.Dark, AppPrefs(theme = ThemeMode.Dark).mode)
    }

    @Test fun searchIgnoresDiacriticsAndFindsEveryWord() {
        val titles = mapOf("Độ mượt nét" to 1, "Giữ màn hình sáng khi viết" to 2)
        assertEquals("do muot net", SettingsIndex.fold("Độ mượt nét"))
        val e = SettingsIndex.all
        val hits = SettingsIndex.search("man hinh", { titles.entries.firstOrNull { _ -> false }?.key ?: if (it.id == "keep_on") "Giữ màn hình sáng khi viết" else "x" }, { "Viết và vẽ" })
        assertEquals(listOf("keep_on"), hits.map { it.id })
        assertTrue(e.map { it.id }.toSet().size == e.size)
    }
}
