package vn.noteri.widget

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class WidgetBg { PAPER, TRANSPARENT, DARK, SYSTEM }
enum class WidgetBorder(val dp: Int) { NONE(0), THIN(1), THICK(3) }

/** Per-widget look, saved per appWidgetId (docs/spec/widgets.md). Colours are ARGB ints. */
@Serializable
data class WidgetStyle(
    /** Doc id (page/sticky), folder id (folder) or Hôm nay card id (countdown). */
    val contentId: String? = null,
    val page: Int = 0,
    /** 0–100 */
    val bgOpacity: Int = 100,
    val border: WidgetBorder = WidgetBorder.NONE,
    val borderColor: Int = BORDER_WHITE,
    /** dp, 0–36 */
    val corner: Int = 24,
    val bg: WidgetBg = WidgetBg.SYSTEM,
    /** 0.85–1.4, calendar widgets */
    val textScale: Float = 1f,
    /** Calendar accent; null = app accent. */
    val accent: Int? = null,
    val tapToZoom: Boolean = true,
    /** Calendar widgets: week starts Monday (false = Sunday). */
    val mondayFirst: Boolean = true,
    val weekNumbers: Boolean = false,
    /** Heat, ring and ticker for important days ("Nhấp nháy ngày quan trọng"). */
    val attention: Boolean = true,
) {
    fun clamped() = copy(bgOpacity = bgOpacity.coerceIn(0, 100), corner = corner.coerceIn(0, 36), textScale = textScale.coerceIn(0.85f, 1.4f), page = page.coerceAtLeast(0))

    companion object {
        const val BORDER_WHITE = 0x99FFFFFF.toInt()
        const val BORDER_BLACK = 0xFF16181D.toInt()
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun encode(s: WidgetStyle): String = json.encodeToString(s.clamped())
        /** Never throws: a damaged or missing value gives the default look. */
        fun decode(raw: String?): WidgetStyle =
            raw?.let { runCatching { json.decodeFromString<WidgetStyle>(it).clamped() }.getOrNull() } ?: WidgetStyle()
    }
}
