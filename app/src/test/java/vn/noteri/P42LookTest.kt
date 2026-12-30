package vn.noteri

import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.AccentPalette
import vn.noteri.core.design.DarkColors
import vn.noteri.core.design.DeskArt
import vn.noteri.core.design.DeskInk
import vn.noteri.core.design.DeskLevel
import vn.noteri.core.design.LightColors
import vn.noteri.core.design.Oklch
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.SignatureBlue
import vn.noteri.core.design.ThemeLook
import vn.noteri.core.design.Tone
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.settings.AppSettings
import vn.noteri.feature.settings.SettingsIndex
import vn.noteri.feature.settings.backupMap
import vn.noteri.feature.settings.restoreMap
import kotlin.math.abs

/** v6 look: the ink wash behind the shell never costs readability, follows every palette and survives a backup. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class P42LookTest {
    private val levels = listOf(DeskLevel.Soft, DeskLevel.Strong)
    private fun looks(level: DeskLevel): List<Pair<String, ThemeLook>> = Tone.entries.flatMap { t ->
        (0 until Palettes.COUNT).map { "$t palette $it $level" to Palettes.look(t, it, desk = level) } +
            (0..345 step 15).flatMap { h -> listOf(0f, 0.5f, 1f).map { s -> "$t hue $h/$s $level" to Palettes.look(t, Palettes.PURE, h.toFloat(), s, level) } }
    }

    @Test fun textReadsOnTheDensestInk() {
        for (level in levels) for ((name, look) in looks(level)) {
            val c = look.colors
            for (g in look.ink!!.extremes(c.bg)) {
                for ((n, fg) in listOf("ink2" to c.ink2, "accent" to c.accent, "danger" to c.danger))
                    assertTrue("$name $n ${AccentPalette.contrast(fg, g)}", AccentPalette.contrast(fg, g) >= AccentPalette.MIN_CONTRAST)
                assertTrue("$name ink ${AccentPalette.contrast(c.ink, g)}", AccentPalette.contrast(c.ink, g) >= (if (level == DeskLevel.Soft) 6.5f else 5f))
            }
            for (g in listOf(c.surface, c.surface2)) for (fg in listOf(c.ink, c.ink2, c.accent, c.danger))
                assertTrue("$name $fg on a surface", AccentPalette.contrast(fg, g) >= AccentPalette.MIN_CONTRAST)
            assertTrue("$name onAccent", AccentPalette.contrast(c.onAccent, c.accent) >= AccentPalette.MIN_CONTRAST)
        }
    }

    /** Secondary text keeps the contrast it had on the plain desk (Dịu: it may at most become as bright as the main text). */
    @Test fun secondaryTextLosesNothing() {
        for (level in levels) for ((name, look) in looks(level)) {
            val flat = if (look.tone == Tone.Light) LightColors else DarkColors
            val c = look.colors
            val worst = look.ink!!.extremes(c.bg).minOf { AccentPalette.contrast(c.ink2, it) }
            if (c.ink2 != c.ink) assertTrue("$name $worst", worst >= AccentPalette.contrast(flat.ink2, flat.bg).coerceAtMost(5.4f) - 0.02f)
        }
        for ((tone, flat) in listOf(Tone.Light to LightColors, Tone.Dark to DarkColors)) for (level in levels) {
            val look = Palettes.look(tone, 0, desk = level)
            val worst = look.ink!!.extremes(look.colors.bg).minOf { AccentPalette.contrast(look.colors.ink2, it) }
            assertTrue("$tone $level $worst", worst >= AccentPalette.contrast(flat.ink2, flat.bg) - 0.02f)
        }
    }

    @Test fun plainDeskChangesNothing() {
        assertNull(Palettes.look(Tone.Light, 0).ink)
        assertEquals(LightColors, Palettes.look(Tone.Light, 0, desk = DeskLevel.Flat).colors)
    }

    @Test fun signatureBlueStaysTheAccentOnTheSoftWash() {
        assertEquals(SignatureBlue, Palettes.look(Tone.Light, 0, desk = DeskLevel.Soft).colors.accent)
        val h = Oklch.of(SignatureBlue)
        assertEquals(0.42f, h.l, 0.01f); assertEquals(268f, h.h, 1.5f)
        val back = h.toColor()
        assertTrue(abs(back.red - SignatureBlue.red) < 0.01f && abs(back.green - SignatureBlue.green) < 0.01f && abs(back.blue - SignatureBlue.blue) < 0.01f)
    }

    /** Blue bleeds to turquoise, olive to yellow: never a jump across the wheel. */
    @Test fun inkTurnsToANeighbouringHue() {
        assertTrue(DeskInk.turn(268f) in -48f..-40f)
        assertTrue(DeskInk.turn(85f) in 5f..20f)
        for (h in 0 until 360) assertTrue(abs(DeskInk.turn(h.toFloat())) <= 48f)
    }

    /** The real picture stays inside the extremes the contrast rules are computed from. */
    @Test fun pictureStaysWithinTheExtremes() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val look = Palettes.look(Tone.Light, 0, desk = DeskLevel.Strong)
        runBlocking { DeskArt.warm(ctx.resources, look) }
        val img = DeskArt.of(look.colors.bg, look.ink!!)
        assertNotNull(img)
        val px = androidx.compose.ui.graphics.PixelMap(IntArray(img!!.width * img.height).also { img.readPixels(it) }, img.width, img.height, 0, img.width)
        val floor = look.ink!!.extremes(look.colors.bg).minOf { AccentPalette.contrast(it, Color.Black) }
        var seen = 0
        for (y in 0 until img.height step 7) for (x in 0 until img.width step 7) {
            val c = px[x, y]
            assertTrue("$x,$y", AccentPalette.contrast(c, Color.Black) >= floor - 0.25f)
            if (c != look.colors.bg) seen++
        }
        assertTrue("the wash covers part of the desk: $seen", seen > 1500)
        for (y in 0 until img.height step 50) assertEquals("left border is clean paper", look.colors.bg, px[0, y])
    }

    @Test fun deskSettingTravelsInABackupAndIsFound() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals("a new install starts on the soft wash", 1, AppPrefs().desk)
        val s = AppSettings(ctx)
        s.setDesk(2); val saved = s.backupMap(); s.setDesk(0)
        s.restoreMap(saved)
        assertEquals(2, s.current().desk)
        val title = { e: vn.noteri.feature.settings.SettingsEntry -> ctx.getString(e.title) }
        assertEquals("desk", SettingsIndex.search("hình nền", title, { ctx.getString(it.title) }).first().id)
        assertTrue(SettingsIndex.search("nền", title, { ctx.getString(it.title) }).any { it.id == "desk" })
        s.setDesk(1)
    }
}
