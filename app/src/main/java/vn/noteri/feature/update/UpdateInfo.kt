package vn.noteri.feature.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Parsed update.json. Every field has a default so a partial file never crashes the app. */
@Serializable
data class UpdateInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val title: String = "",
    val notes: List<String> = emptyList(),
    val image: String = "",
    val apk: String = "",
    val minSdk: Int = 0,
) {
    /** Bold heading above the notes: first line, or [fallback]. */
    fun heading(fallback: String): String = notes.firstOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    fun bodyNotes(): List<String> = if (notes.size > 1) notes.drop(1) else emptyList()
}

object UpdateRules {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    /** Null when the text is not usable JSON or has no valid versionCode/apk. */
    fun parse(text: String): UpdateInfo? = try {
        json.decodeFromString<UpdateInfo>(text).takeIf { it.versionCode > 0 && it.apk.startsWith("https://") }
    } catch (_: Exception) {
        null
    }

    fun encode(info: UpdateInfo): String = json.encodeToString(UpdateInfo.serializer(), info)

    /** True when [info] is newer than what is installed and fits this device. */
    fun isNewer(info: UpdateInfo, installedCode: Int, sdk: Int): Boolean =
        info.versionCode > installedCode && (info.minSdk == 0 || sdk >= info.minSdk)

    fun isSnoozed(info: UpdateInfo, snoozedCode: Int, snoozedUntil: Long, now: Long): Boolean =
        snoozedCode == info.versionCode && now < snoozedUntil

    fun shouldCheck(lastCheck: Long, now: Long): Boolean = now - lastCheck >= CHECK_EVERY_MS || lastCheck > now

    const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000
    const val SNOOZE_MS = 24L * 60 * 60 * 1000
}
