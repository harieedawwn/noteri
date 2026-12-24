Status: CLAIMED 2026-12-24T23:57Z
Needs: none
Touches: app/src/main/java/vn/noteri/feature/calendar/**, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/core/data/today/**, app/src/main/java/vn/noteri/core/data/library/**, app/src/main/java/vn/noteri/core/design/CalendarDims.kt, app/src/main/res/values/strings_calendar.xml
Model: Opus 5.6 · medium — gesture feel across three calendar views, needs judgement
Chain: no
Deploy: yes
Read: docs/spec/v5/principles.md, docs/spec/v3/calendar.md, docs/DESIGN.md (Motion), skill anthropic-skills:art-direction if available

# P37 · Lịch một mạch, kéo thả ở Thư viện

## Goal
The Lịch tab feels like one solid object: periods follow the finger, the three views behave the same, nothing pops in late, and
events and to-dos can be dragged. In the library, folders can be picked up and rearranged as easily as notes.

## Fixed
Causes found in the code (verify, then fix):
- `CalendarGestures` decides after release (18 % threshold) and `AnimatedContent` then plays a separate slide: nothing follows
  the finger, and a fast second swipe is lost. Replace it with a real pager per view (anchor ± pages, neighbours composed,
  fling and settle), nested so the tab pager (Thư viện ↔ Lịch) only gets the swipe that starts on the header or tab bar.
- A tap on a day does three different things: full month opens a sheet, compact month selects, week jumps to Ngày.
  One table for all views:

| Gesture | Day (any view) | Event / to-do block | Empty hour (Ngày, Tuần) |
|---|---|---|---|
| tap | select; agenda of that day shows below or in a half sheet that keeps the calendar visible | event sheet of the app: title, time, calendar, Sửa, Xoá, "Mở trong Lịch" | nothing |
| tap the selected day again | open Ngày | | |
| long-press | day sheet (colour, note, important) | pick up and drag | new event draft, 60 min, drag to resize |
| pinch | zoom Tháng ↔ Tuần ↔ Ngày around the fingers (as now) | | |

- Initial flows (`monday`, events, marks, to-dos) start empty or default and pop in one after another. `AppSettings.last` exists
  since P36; the first frame must wait for local data (to-dos, marks, timetable are Room, < 50 ms) and keep the last events
  while new months load, including months more than one page away (cache by month, prefetch ± 2).
- Scroll position of the hour timeline is shared between days and weeks (today it resets to 07:00 on every page).
- Selecting a day in a six-week month must not change row heights of neighbours: every month page uses the same grid height.
- `today` must roll over at midnight and on resume.
- Drag: to-dos and non-recurring writable events move by day (Tháng) and by day + time in 15-minute steps (Ngày, Tuần), with a live
  time label, edge auto-scroll and page turn when held at the side for 600 ms, haptic tick per step, and Hoàn tác. Recurring or
  read-only events lift slightly, shake once and say why in one line.
- Library: folders reorder and drop into other folders (no cycles, `moveFolder` refuses them), docs drop on folders in the
  horizontal shelf (it auto-scrolls at its edges), the dragged cell settles with a spring instead of jumping. Reorder writes use
  `reorderDocs`; the held-order mechanism is `DragState.pending` (P36); do the same for folders.
- P36 already did the cover cache and recomposition fixes in the library: do not redo them.

## Done when
- [ ] Unit tests: pager index ↔ period for Ngày/Tuần/Tháng across year ends and week starts; drag maths (15-minute snap, midnight clamp, day change); recurring events refused; folder reorder and cycle refusal
- [ ] Compose test: a swipe held half way shows both periods; two quick swipes move two periods; tapping a day gives the same callback in all views
- [ ] Compose test: the first drawn frame of Lịch with seeded data already shows the to-dos and marks
- [ ] Contact sheet: three views, light + dark, 360 dp and tablet landscape, with 5 events on one day and 60-character Vietnamese titles; nothing clipped or overlapping
- [ ] CI green, `[deploy]`, release/notes.md rewritten

## Not now
- Editing recurring series, a year view, a new calendar look

## Log
