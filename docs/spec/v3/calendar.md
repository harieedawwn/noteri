# P19 "Lịch" tab (replaces "Hôm nay") — artboard CalendarV3

## Views
Header: year (small) + title ("Tháng 12" / "Tuần 49" / "Thứ Tư, 2 tháng 12"), "Hôm nay" button, gear.
Segmented control Ngày | Tuần | Tháng.
- **Tháng, kiểu "Đủ"** (default, like the user's calendar widget): always 6 week rows, so row heights never change between
  months. Each cell shows the day number, the day's colour as a soft fill, up to 3 one-line chips (events, tasks, day note)
  with "+2" overflow; done tasks struck through; today = filled accent circle; selected day = accent outline; important days
  = strong fill + countdown label ("12 ngày").
- **Tháng, kiểu "Gọn"**: compact month (6 rows, dots under days), the agenda of the selected day below, and quick add.
  The square button next to the segmented control switches Đủ ↔ Gọn (remembered).
- **Tuần**: 7 columns, 24 h starting at 07:00, all-day row (all-day events, tasks without a time, day note), now-line.
- **Ngày**: 7-day strip, important-day banner ("Còn 12 ngày: Kiểm tra Lý"), the same hour grid, tasks under it.

Timed to-dos sit on the hour grid as outlined 30-minute blocks; events are filled. Hour lines and labels stay still while days
slide over them, and one vertical position is shared by all days and weeks.

## Gestures (the same in every view)
| Gesture | Day | Event / to-do | Empty hour (Ngày, Tuần) |
|---|---|---|---|
| tap | select; its agenda shows below (Gọn) or in a non-modal half sheet (Đủ, Tuần) | sheet: title, time, calendar, Sửa, Xoá, "Mở trong Lịch" | nothing |
| tap the selected day again | open Ngày | | |
| long-press | day sheet | pick up and drag | new event, 60 min, drag to resize |
| pinch | zoom Tháng ↔ Tuần ↔ Ngày onto the day under the fingers | | |
| swipe | neighbour period, follows the finger; the week strip moves a week, an agenda moves a day | | |

In a month cell the whole cell is the day for a tap; its chips can only be picked up. Swipes that start on the header or tab bar
belong to the tab pager.
- Drag: by day in Tháng, by day + 15 minutes in Ngày/Tuần. A block never crosses midnight; an untouched start keeps odd minutes.
  A to-do dropped on the all-day row of Tuần loses its time (and reminder); events never switch between timed and all-day by drag.
  Holding at the side for 600 ms turns the page, holding at the top or bottom scrolls. Every move offers Hoàn tác.
- Recurring events, read-only calendars and invitations the user may not change lift a little, shake once and say why.
- Deleting an event hides it at once; the device calendar is written when the undo time is over (or the app goes to the background).

## Data flow
`CalendarViewModel.local` (week start, marks, to-dos, timetable) is null until Room has answered; nothing is drawn before that.
`EventMonths` caches device events by month (± 2 prefetched) and keeps old events on screen while it reads. `PeriodPager` maps
pages to dates (`PeriodMath`). `drag/` holds the long-press gesture; targets register themselves with `Modifier.hitTarget`.

## Day sheet
Day colour (DayColors palette + none), "Ngày quan trọng" switch (adds countdown + widget attention), day note,
tasks (add with optional time + reminder), events of that day (tap → event sheet), "Thêm sự kiện" (writes to a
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
