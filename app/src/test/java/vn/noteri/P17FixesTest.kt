package vn.noteri

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.feature.calibrate.Trail
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.library.ShortUnit
import vn.noteri.feature.library.shortDate
import vn.noteri.feature.library.shortTime
import vn.noteri.feature.library.untitledStamp
import vn.noteri.feature.update.UpdateCapsule
import vn.noteri.feature.update.UpdateInfo
import vn.noteri.feature.update.UpdateRules
import vn.noteri.feature.update.UpdateUi
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class P17FixesTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun trailKeepsOneSubpathPerStroke() {
        val t = Trail()
        t.startStroke(); t.add(Offset(0f, 0f)); t.add(Offset(5f, 5f))
        t.startStroke(); t.add(Offset(90f, 90f)); t.add(Offset(95f, 95f))
        assertEquals(2, t.strokes.size)
        assertEquals(listOf(Offset(90f, 90f), Offset(95f, 95f)), t.strokes[1])
        assertEquals(4, t.pointCount)
        t.clear(); assertTrue(t.isEmpty)
    }

    @Test fun markerToolIsGoneFromDock() {
        assertFalse(ToolRegistry.all.any { it.id == "marker" })
        assertEquals("pen", ToolRegistry.byId("marker").id)
    }

    @Test fun shortTimes() {
        val now = ms(2026, 12, 2, 15, 0)
        assertEquals(ShortUnit.NOW, shortTime(now, now - 30_000, zone).unit)
        assertEquals(16, shortTime(now, now - 16 * 60_000, zone).n)
        assertEquals(ShortUnit.MINUTES, shortTime(now, now - 16 * 60_000, zone).unit)
        assertEquals(ShortUnit.HOURS, shortTime(now, ms(2026, 12, 2, 10, 0), zone).unit)
        assertEquals(5, shortTime(now, ms(2026, 12, 2, 10, 0), zone).n)
        assertEquals(ShortUnit.YESTERDAY, shortTime(now, ms(2026, 12, 1, 23, 0), zone).unit)
        assertEquals(ShortUnit.DATE, shortTime(now, ms(2026, 10, 21, 8, 0), zone).unit)
        assertEquals("21/10", shortDate(LocalDate.of(2026, 10, 21), LocalDate.of(2026, 12, 2)))
        assertEquals("21/10/2025", shortDate(LocalDate.of(2025, 10, 21), LocalDate.of(2026, 12, 2)))
    }

    @Test fun untitledPagesGetDateTimeTitle() {
        assertEquals("2/12, 14:39", untitledStamp(ms(2026, 12, 2, 14, 39), zone))
    }

    @Test fun updateCapsuleAndDialogGating() {
        val info = UpdateInfo(versionCode = 9, apk = "https://x/a.apk")
        val ready = UpdateUi.Ready(info, File("a"))
        assertEquals(UpdateCapsule.Ready, UpdateRules.capsuleOf(ready))
        assertEquals(UpdateCapsule.Offer, UpdateRules.capsuleOf(UpdateUi.Available(info)))
        assertEquals(UpdateCapsule.None, UpdateRules.capsuleOf(UpdateUi.Downloading(info, null)))
        assertEquals(UpdateCapsule.None, UpdateRules.capsuleOf(UpdateUi.None))
        assertEquals(UpdateUi.None, UpdateRules.dialogState(ready, open = false))
        assertEquals(ready, UpdateRules.dialogState(ready, open = true))
        val updated = UpdateUi.Updated(null, "2.0")
        assertEquals(updated, UpdateRules.dialogState(updated, open = false))
    }
}
