# P19 "Lịch" tab (replaces "Hôm nay") — artboard CalendarV3

## Views
Header: year (small) + title ("Tháng 12" / "Tuần 49" / "Thứ Tư, 2 tháng 12"), "Hôm nay" button, gear.
Segmented control Ngày | Tuần | Tháng. Pinch on the calendar also switches view (pinch out: Tháng → Tuần → Ngày; in: back),
with a zoom transition centred on the pinched day. Swipe left/right = previous/next period.
- **Tháng, kiểu "Đủ"** (default, like the user's calendar widget): 5–6 week rows filling the screen, each cell shows the day
  number, the day's colour as a soft fill, up to 3 one-line chips (events, tasks, day note) with "+2" overflow; done tasks
  struck through; today = filled accent circle; important days = strong fill + countdown label ("12 ngày").
- **Tháng, kiểu "Gọn"**: compact month (dots under days) + agenda list of the selected day below (events with colour bar
  and time, tasks with check circles, day note), and the quick-add field.
  The square button next to the segmented control switches Đủ ↔ Gọn (remembered).
- **Tuần**: 7 columns, hours 07–21 (scrollable 00–24), event blocks, all-day row, now-line.
- **Ngày**: horizontal 7-day strip, important-day banner ("Còn 12 ngày: Kiểm tra Lý"), hour timeline with event blocks,
  tasks section under the timeline.
Tap a day (month) = select (Gọn) or open its day sheet (Đủ). Long-press a day = day sheet directly.

## Day sheet
Day colour (DayColors palette + none), "Ngày quan trọng" switch (adds countdown + widget attention), day note,
tasks (add with optional time + reminder), events of that day (tap → system calendar event), "Thêm sự kiện" (writes to a
chosen Google calendar via CalendarContract).

## Quick add with natural language (smart, offline)
Single field "Thêm: “Kiểm tra Lý thứ 6 lúc 7h”…". Parser `NlDateParser.kt` understands Vietnamese: hôm nay, mai, ngày kia,
thứ 2–7, chủ nhật, tuần sau, "15/12", "15 tháng 12", "7h", "7h30", "19:30", "sáng/chiều/tối", "lúc", "nhắc trước 10p",
"cả ngày", "quan trọng". Shows a live preview chip of what it understood before saving (date, time, reminder). Creates a
task (no time) or a Google event (time) — default target set in settings. Fantastical made this famous; keep ours small
and exact. Unit tests with ≥ 40 phrases.

## Timetable ("Thời khoá biểu") — for students
Settings → Lịch: a weekly grid (periods × T2–T7) the user fills once (subject, room, colour). Shows as faint blocks in
Ngày/Tuần views and powers the Timetable widget. Import from a photo is out of scope.

## Data
Existing Room tables (Todo, DayMark…) extended: DayMark(date, colorIndex?, important: Boolean, note?), Todo(date?, time?,
reminderMinutes?, done, text), TimetableSlot(weekday, start, end, subject, room?, colorIndex). Migration + tests.
Remove the old Today card registry/cards UI; keep repositories the widgets use.
