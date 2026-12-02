package vn.noteri.feature.library

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short "when" for library cells: "16 phút", "5 giờ", "Hôm qua", "21/10" (pure, unit-tested). */
enum class ShortUnit { NOW, MINUTES, HOURS, YESTERDAY, DATE }
data class ShortTime(val unit: ShortUnit, val n: Int = 0, val date: LocalDate? = null)

fun shortTime(nowMs: Long, thenMs: Long, zone: ZoneId = ZoneId.systemDefault()): ShortTime {
    val delta = nowMs - thenMs
    if (delta < 60_000) return ShortTime(ShortUnit.NOW)
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val day = Instant.ofEpochMilli(thenMs).atZone(zone).toLocalDate()
    return when {
        delta < 3_600_000 -> ShortTime(ShortUnit.MINUTES, (delta / 60_000).toInt())
        day == today -> ShortTime(ShortUnit.HOURS, (delta / 3_600_000).toInt())
        day == today.minusDays(1) -> ShortTime(ShortUnit.YESTERDAY)
        else -> ShortTime(ShortUnit.DATE, date = day)
    }
}

private val VI = Locale.forLanguageTag("vi-VN")
private val DAY_MONTH = DateTimeFormatter.ofPattern("d/M", VI)
private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d/M/yyyy", VI)
private val STAMP = DateTimeFormatter.ofPattern("d/M, HH:mm", VI)

/** "21/10"; with the year when it is not the current one. */
fun shortDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    date.format(if (date.year == today.year) DAY_MONTH else DAY_MONTH_YEAR)

/** "2/12, 14:39" – the date-time part of the title of an untitled page ("Ghi chú 2/12, 14:39"). */
fun untitledStamp(createdMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(createdMs).atZone(zone).format(STAMP)
