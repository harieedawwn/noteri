package vn.noteri.feature.calendar

import java.text.Normalizer
import java.time.LocalDate

/** What the quick-add field understood. [time] = minutes since midnight; [date]/[time] are null when the text did not say. */
data class ParsedEntry(
    val title: String,
    val date: LocalDate?,
    val time: Int?,
    val reminderMinutes: Int?,
    val allDay: Boolean,
    val important: Boolean,
) {
    /** True when anything besides the title was recognised (the preview chip shows then). */
    val understood: Boolean get() = date != null || time != null || reminderMinutes != null || allDay || important
}

/**
 * Offline Vietnamese date/time parser for the quick-add field ("Kiểm tra Lý thứ 6 lúc 7h").
 * Works on a diacritic-folded copy of the text (same length, so spans map back to the original); a few ambiguous
 * words (sáng, mốt, Mai the name) are checked against the original spelling.
 */
object NlDateParser {
    private const val LETTERS = "a-z0-9"
    private fun w(p: String) = Regex("(?<![$LETTERS])(?:$p)(?![$LETTERS])")

    private val RE_IMPORTANT = w("quan\\s*trong")
    private val RE_ALLDAY = w("ca\\s+ngay")
    private val RE_REMIND_N = w("nhac\\s+(?:truoc\\s+)?(\\d{1,3})\\s*(p|ph|phut|h|g|gio|tieng|ngay)")
    private val RE_REMIND_0 = w("nhac\\s+(?:dung\\s+gio|luc\\s+do|ngay\\s+luc\\s+do)")
    private val RE_SLASH = w("(?:ngay\\s+)?(\\d{1,2})\\s*/\\s*(\\d{1,2})(?:\\s*/\\s*(\\d{4}|\\d{2}))?")
    private val RE_THANG = w("(?:ngay\\s+)?(\\d{1,2})\\s+thang\\s+(\\d{1,2})(?:\\s+nam\\s+(\\d{4}))?")
    private val RE_NGAY_N = Regex("(?<![$LETTERS])ngay\\s+(\\d{1,2})(?![$LETTERS:/])")
    private val RE_TODAY = w("hom\\s+nay|bay\\s+gio")
    private val RE_YESTERDAY = w("hom\\s+qua")
    private val RE_PERIOD_NAY = w("(sang|trua|chieu|toi|dem)\\s+nay")
    private val RE_TOMORROW = w("(?:ngay\\s+)?mai")
    private val RE_AFTER = w("(?:ngay\\s+)?(?:kia|mot)")
    private val RE_WEEKDAY = w("(?:vao\\s+)?(?:(?:ngay\\s+)?thu\\s*([2-7])|thu\\s+(hai|ba|tu|nam|sau|bay)|t([2-7])|chu\\s*nhat|cn)")
    private val RE_WEEK_MOD = w("tuan\\s+(sau|toi|nay)(?:\\s+nua)?")
    private val RE_HM = w("(?:(?:luc|vao|khoang)\\s+)?(\\d{1,2})\\s*(?:h|gio|g)(?:\\s*(\\d{2})(?![0-9])|\\s*(ruoi))?")
    private val RE_COLON = w("(?:(?:luc|vao|khoang)\\s+)?(\\d{1,2}):(\\d{2})")
    private val RE_PERIOD = w("sang|trua|chieu|toi|dem")
    private val EDGE_WORDS = setOf("vao", "luc", "khoang", "ngay", "nhac", "truoc", "va")

    private val NAMES = mapOf("hai" to 1, "ba" to 2, "tu" to 3, "nam" to 4, "sau" to 5, "bay" to 6)
    private val PERIOD_DEFAULT = mapOf("sang" to 8 * 60, "trua" to 12 * 60, "chieu" to 15 * 60, "toi" to 19 * 60, "dem" to 21 * 60)

    /** Same-length, lower-case, diacritic-free copy of [s] (đ → d). */
    internal fun fold(s: String): String = buildString(s.length) {
        for (ch in s) append(
            when (ch) {
                'đ', 'Đ' -> 'd'
                else -> if (ch.code < 128) ch.lowercaseChar() else Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)[0].lowercaseChar()
            },
        )
    }

    fun parse(input: String, today: LocalDate, nowMinutes: Int? = null, weekStartsMonday: Boolean = true): ParsedEntry {
        val orig = Normalizer.normalize(input, Normalizer.Form.NFC)
        val n = fold(orig)
        val used = BooleanArray(n.length)
        val ascii = orig.all { it.code < 128 }
        fun free(r: IntRange) = r.none { used[it] }
        fun claim(r: IntRange) { for (i in r) used[i] = true }
        /** First match of [re] that is free and passes [ok]; claims it. */
        fun find(re: Regex, ok: (MatchResult) -> Boolean = { true }): MatchResult? {
            var from = 0
            while (from <= n.length) {
                val m = re.find(n, from) ?: return null
                if (free(m.range) && ok(m)) return m.also { claim(it.range) }
                from = m.range.first + 1
            }
            return null
        }
        fun spelled(m: MatchResult, vararg forms: String) = ascii || forms.any { orig.substring(m.range).lowercase().endsWith(it) }

        val important = find(RE_IMPORTANT) != null
        val allDay = find(RE_ALLDAY) != null
        val reminder = find(RE_REMIND_N)?.let { m ->
            val k = m.groupValues[1].toInt()
            when (m.groupValues[2]) { "h", "g", "gio", "tieng" -> k * 60; "ngay" -> k * 1440; else -> k }
        } ?: find(RE_REMIND_0)?.let { 0 }

        var date: LocalDate? = null
        var periodHint: String? = null
        find(RE_SLASH) { validDate(it.groupValues[1], it.groupValues[2], it.groupValues[3], today) != null }
            ?.let { date = validDate(it.groupValues[1], it.groupValues[2], it.groupValues[3], today) }
        if (date == null) find(RE_THANG) { validDate(it.groupValues[1], it.groupValues[2], it.groupValues[3], today) != null }
            ?.let { date = validDate(it.groupValues[1], it.groupValues[2], it.groupValues[3], today) }
        if (date == null) find(RE_NGAY_N) { dayOnly(it.groupValues[1].toInt(), today) != null }
            ?.let { date = dayOnly(it.groupValues[1].toInt(), today) }
        if (date == null) find(RE_PERIOD_NAY)?.let { date = today; periodHint = it.groupValues[1] }
        if (date == null) find(RE_TODAY)?.let { date = today }
        if (date == null) find(RE_YESTERDAY)?.let { date = today.minusDays(1) }
        if (date == null) find(RE_AFTER) { spelled(it, "kia", "mốt") }?.let { date = today.plusDays(2) }
        if (date == null) find(RE_TOMORROW) { m -> orig.substring(m.range).let { it.endsWith("mai") || m.range.first == 0 || n.startsWith("ngay", m.range.first) } }
            ?.let { date = today.plusDays(1) }

        val weekMod = find(RE_WEEK_MOD)?.groupValues?.get(1)
        val wd = if (date == null) find(RE_WEEKDAY) else null
        if (wd != null) {
            val target = (wd.groupValues[1].ifEmpty { wd.groupValues[3] }.toIntOrNull()?.minus(1)) ?: NAMES[wd.groupValues[2]] ?: SUNDAY
            date = weekdayDate(today, target, weekMod, weekStartsMonday)
        } else if (weekMod != null && date == null) {
            date = if (weekMod == "nay") today else today.plusDays(7)
        }

        var time: Int? = null
        find(RE_COLON) { it.groupValues[1].toInt() < 24 && it.groupValues[2].toInt() < 60 }
            ?.let { time = it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
        if (time == null) find(RE_HM) { it.groupValues[1].toInt() < 24 && (it.groupValues[2].toIntOrNull() ?: 0) < 60 }?.let {
            time = it.groupValues[1].toInt() * 60 + (if (it.groupValues[3].isNotEmpty()) 30 else it.groupValues[2].toIntOrNull() ?: 0)
        }
        val period = find(RE_PERIOD) { spelled(it, "sáng", "trưa", "chiều", "tối", "đêm") }?.value ?: periodHint
        if (period != null) {
            val t = time
            time = if (t == null) PERIOD_DEFAULT.getValue(period) else applyPeriod(t, period)
        }
        if (date == null && time != null) {
            val tomorrow = nowMinutes != null && time!! < nowMinutes && period == null
            date = if (tomorrow) today.plusDays(1) else today
        }
        return ParsedEntry(cleanTitle(orig, n, used), date, time, reminder, allDay, important)
    }

    private const val SUNDAY = 7

    private fun applyPeriod(t: Int, period: String): Int {
        val h = t / 60
        val m = t % 60
        val hh = when (period) {
            "trua" -> if (h in 1..4) h + 12 else h
            "chieu" -> if (h in 1..11) h + 12 else h
            "toi" -> if (h in 1..11) h + 12 else h
            "dem" -> when { h in 6..11 -> h + 12; h == 12 -> 0; else -> h }
            else -> h
        }
        return hh * 60 + m
    }

    private fun validDate(d: String, m: String, y: String, today: LocalDate): LocalDate? = runCatching {
        val day = d.toInt()
        val month = m.toInt()
        if (y.isNotEmpty()) return@runCatching LocalDate.of(y.toInt().let { if (it < 100) 2000 + it else it }, month, day)
        val c = LocalDate.of(today.year, month, day)
        if (c < today) c.plusYears(1) else c
    }.getOrNull()

    /** "ngày 15": that day of this month, or of the next month that has it, when already past. */
    private fun dayOnly(day: Int, today: LocalDate): LocalDate? {
        if (day !in 1..31) return null
        var ym = java.time.YearMonth.from(today)
        repeat(MONTHS_AHEAD) {
            if (day <= ym.lengthOfMonth() && !ym.atDay(day).isBefore(today)) return ym.atDay(day)
            ym = ym.plusMonths(1)
        }
        return null
    }

    private const val MONTHS_AHEAD = 13

    /** [target] 1 = Monday … 7 = Sunday. [mod] "sau"/"toi" = next week, "nay" = this week, null = next occurrence (today counts). */
    internal fun weekdayDate(today: LocalDate, target: Int, mod: String?, monday: Boolean): LocalDate {
        if (mod == null) return today.plusDays(((target - today.dayOfWeek.value + 7) % 7).toLong())
        val start = today.minusDays(if (monday) (today.dayOfWeek.value - 1).toLong() else (today.dayOfWeek.value % 7).toLong())
        val first = if (monday) 1 else SUNDAY
        val offset = ((target - first + 7) % 7).toLong()
        return start.plusDays(offset + if (mod == "nay") 0 else 7)
    }

    private fun cleanTitle(orig: String, n: String, used: BooleanArray): String {
        val sb = StringBuilder()
        var gap = false
        for (i in orig.indices) {
            if (used[i]) { gap = true; continue }
            if (gap && sb.isNotEmpty()) sb.append(' ')
            gap = false
            sb.append(orig[i])
        }
        val tokens = sb.toString().split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
        fun edge(t: String) = fold(t).trim(',', ';', ':', '-', '–', '—', '.') in EDGE_WORDS || t.all { it in ",;:-–—." }
        while (tokens.isNotEmpty() && edge(tokens.first())) tokens.removeAt(0)
        while (tokens.isNotEmpty() && edge(tokens.last())) tokens.removeAt(tokens.lastIndex)
        return tokens.joinToString(" ").trim().trimEnd(',', ';', ':', '-', '–', '—').trim()
    }
}
