# Hôm nay (swipe right from Thư viện) + home-screen widgets

Layout from the preview's "Hôm nay" page: big date ("Thứ Ba, 1/12"), month/year on the right, week strip (7 days,
today filled with accent, a dot under days that have events, swipe the strip to change week, tap a day to show
that day), then a column of cards. Each card is a `TodayCard` type registered in `feature/today/cards/CardRegistry.kt`.

## Cards (one file each)
- `AgendaCard` "Lịch hôm nay": events from CalendarContract.Instances for the selected day, all visible calendars,
  colour dot from the calendar colour, time column (tabular), title, location/duration. Tap → system calendar event
  (ACTION_VIEW on the event URI). "+" → add-event sheet (title, time, calendar picker among writable calendars)
  inserting via CalendarContract (syncs to Google). Washi tape strip on top of this card only.
  Without permission: card shows "Kết nối Google Lịch" button → runtime permission; if denied twice, button opens app settings.
- `TodoCard` "Việc cần làm": Room todos, add inline, check animates (160ms fill), swipe to delete with undo.
- `QuickNoteCard` "Ghi nhanh": sticky note look (#FFF1A8 / dark #5A5126, slight −1.5° rotation), tap to edit
  text (optional handwriting: opens a mini ink canvas, stored as a NOTE doc).
- `CountdownCard` "Đếm ngược": title + date, big number of days left.
- `MonthCard`: mini month grid, event dots.
- `RecentDocCard`: last opened notebook cover + "Mở tiếp".
Cards sit in a 2-column grid with spans (agenda = full width, small cards half). "Sửa bố cục" mode: long-press a
card → wiggle-free edit mode with drag handles to reorder, remove (×), and "Thêm thẻ" sheet listing card types.
Order/config saved in Room `TodayCard`.

## Home-screen widgets (Glance, `widget/`)
Agenda (today's events + to-dos count), Ghi nhanh (a sticky note, tap to edit), Đếm ngược, Vở gần đây (cover tap
opens editor via deep link). Same tokens; respect system dark mode; corner radius from the launcher
(`android:widgetFeatures`), previews (`previewLayout`) for the picker. Update on data change + every 30 min.

## Tests
Repository maps CalendarContract cursors (fake ContentProvider / Robolectric shadow) to `AgendaItem` correctly,
including all-day and multi-day events, and recurring instances.
