package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.feature.update.UpdateInfo
import vn.noteri.feature.update.UpdateRules

class UpdateRulesTest {
    private val json = """{"versionCode":48,"versionName":"2.0.48","title":"Có gì mới","notes":["Một","Hai"],"image":"","apk":"https://x/Noteri.apk","minSdk":28}"""

    @Test fun parsesFullFile() {
        val i = UpdateRules.parse(json)!!
        assertEquals(48, i.versionCode); assertEquals(listOf("Một", "Hai"), i.notes)
    }

    @Test fun missingOptionalFieldsUseDefaults() {
        val i = UpdateRules.parse("""{"versionCode":5,"apk":"https://x/a.apk"}""")!!
        assertEquals("", i.image); assertTrue(i.notes.isEmpty()); assertEquals(0, i.minSdk)
    }

    @Test fun rejectsGarbageAndMissingCode() {
        assertNull(UpdateRules.parse("<html>404</html>"))
        assertNull(UpdateRules.parse("""{"apk":"https://x"}"""))
        assertNull(UpdateRules.parse("""{"versionCode":3,"apk":"http://insecure"}"""))
        assertNotNull(UpdateRules.parse(json))
    }

    @Test fun versionCompareAndMinSdk() {
        val i = UpdateInfo(versionCode = 10, minSdk = 30)
        assertTrue(UpdateRules.isNewer(i, 9, 34))
        assertFalse(UpdateRules.isNewer(i, 10, 34))
        assertFalse(UpdateRules.isNewer(i, 9, 28))
    }

    @Test fun snoozeAppliesOnlyToSameVersionWithin24h() {
        val i = UpdateInfo(versionCode = 7)
        assertTrue(UpdateRules.isSnoozed(i, 7, 1000, 999))
        assertFalse(UpdateRules.isSnoozed(i, 7, 1000, 1000))
        assertFalse(UpdateRules.isSnoozed(i, 6, 1000, 500))
    }

    @Test fun checkEverySixHours() {
        assertTrue(UpdateRules.shouldCheck(0, UpdateRules.CHECK_EVERY_MS))
        assertFalse(UpdateRules.shouldCheck(1000, 2000))
        assertTrue(UpdateRules.shouldCheck(5000, 1000))
    }

    @Test fun headingFallsBack() {
        assertEquals("X", UpdateInfo().heading("X"))
        assertEquals("Một", UpdateInfo(notes = listOf("Một", "Hai")).heading("X"))
    }
}
