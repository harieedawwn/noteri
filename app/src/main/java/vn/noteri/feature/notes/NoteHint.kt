package vn.noteri.feature.notes

import vn.noteri.widget.CalendarText
import vn.noteri.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import vn.noteri.feature.calendar.NlDateParser
import java.time.LocalDate

/** A line that reads like something to remember: "Nộp bài Văn thứ 6 7h". [time] = minutes since midnight. */
data class NoteHint(val title: String, val date: LocalDate, val time: Int?) {
    /** "T6 1/1, 7:00" */
    @Composable
    fun whenText(today: LocalDate = LocalDate.now()): String {
        val day = when (date) {
            today -> stringResource(R.string.note_today)
            today.plusDays(1) -> stringResource(R.string.note_tomorrow)
            else -> "${CalendarText.weekday(date.dayOfWeek)} ${date.dayOfMonth}/${date.monthValue}"
        }
        return if (time == null) day else "$day, %d:%02d".format(time / 60, time % 60)
    }

    companion object {
        /** Null when [line] names no day or hour, or one that is over. */
        fun of(line: String, today: LocalDate, nowMinutes: Int): NoteHint? {
            if (line.length < 4) return null
            val p = NlDateParser.parse(line, today, nowMinutes)
            if (p.date == null && p.time == null) return null
            val date = p.date ?: if (p.time!! > nowMinutes) today else today.plusDays(1)
            if (p.title.isBlank() || date < today || date == today && p.time != null && p.time <= nowMinutes) return null
            return NoteHint(p.title.trim(), date, p.time)
        }
    }
}
