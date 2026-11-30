# Hôm nay (swipe right from Thư viện) + home-screen widgets

Layout from the preview's "Hôm nay" page: large title "Hôm nay" + date line, week strip (7 days, today filled with
accent, user-coloured days show their colour, swipe the strip to change week, tap a day to show that day, long-press a
day → day sheet: colour picker, day note, add task with time + reminder), then a column of cards.

## Day data (Room)
`DayMark(date, color?, note?)`, `Todo(id, date?, time?, reminderMinutes?, text, done, order)`. Tasks with a date appear
in that day's calendar cell (month/week widgets and the month card), done ones struck through (as in the user's current
calendar widget). Reminders: docs/spec/update-and-permissions.md#reminders. Each card is a `TodayCard` type registered in `feature/today/cards/CardRegistry.kt`.

## Cards (one file each)
- `AgendaCard` "Lịch hôm nay": events from CalendarContract.Instances for the selected day, all visible calendars,
  colour dot from the calendar colour, time column (tabular), title, location/duration. Tap → system calendar event
  (ACTION_VIEW on the event URI). "+" → add-event sheet (title, time, calendar picker among writable calendars)
  inserting via CalendarContract (syncs to Google).
  Without permission: card shows "Kết nối Google Lịch" button → runtime permission; if denied twice, button opens app settings.
- `TodoCard` "Việc cần làm": Room todos, add inline, check animates (160ms fill), swipe to delete with undo.
- `QuickNoteCard` "Ghi nhanh": lined pale-yellow paper (#FFF4C2), no rotation, tap to edit
  text (optional handwriting: opens a mini ink canvas, stored as a NOTE doc).
- `CountdownCard` "Đếm ngược": title + date, big number of days left.
- `MonthCard`: month grid with day colours and 1-line labels per cell (same renderer as the Month widget).
- `RecentDocCard`: last opened notebook cover + "Mở tiếp".
Cards sit in a 2-column grid with spans (agenda = full width, small cards half). "Sửa bố cục" mode: long-press a
card → wiggle-free edit mode with drag handles to reorder, remove (×), and "Thêm thẻ" sheet listing card types.
Order/config saved in Room `TodayCard`.

## Home-screen widgets
See docs/spec/widgets.md (own phase).

## Tests
Repository maps CalendarContract cursors (fake ContentProvider / Robolectric shadow) to `AgendaItem` correctly,
including all-day and multi-day events, and recurring instances.
