Status: DONE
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
- [x] Unit tests: pager index ↔ period for Ngày/Tuần/Tháng across year ends and week starts; drag maths (15-minute snap, midnight clamp, day change); recurring events refused; folder reorder and cycle refusal
- [x] Compose test: a swipe held half way shows both periods; two quick swipes move two periods; tapping a day gives the same callback in all views
- [x] Compose test: the first drawn frame of Lịch with seeded data already shows the to-dos and marks
- [x] Contact sheet: three views, light + dark, 360 dp and tablet landscape, with 5 events on one day and 60-character Vietnamese titles; nothing clipped or overlapping
- [x] CI green, `[deploy]`, release/notes.md rewritten

## Not now
- Editing recurring series, a year view, a new calendar look

## Log
### 25/12/2026
Changed: `PeriodPager` + `PeriodMath` (one pager type for all views, a second quick swipe counts from the page the first was heading to),
`HoursView` (Ngày and Tuần share one hour grid and one scroll position), `DayPeek` (non-modal agenda), `ItemSheet`, `EventMonths`
(month cache), `CalendarViewModel.local` (nothing drawn before Room answers), `drag/` (one long-press gesture above the pagers).
Library: `DragState` handles docs and folders, `LiftDrag` replaces `detectDragGesturesAfterLongPress`, `reorderFolders`.

Gotchas
- Lazy grid item offsets leave out the content padding. The old library drag compared them with raw pointer positions, so it picked up the
  cell below when pressed near its bottom. `Slots` adds the padding.
- Long press is watched on the Initial pass above lists and pagers; children keep only taps. TalkBack gets the long press through semantics.
- With `mainClock.autoAdvance = false`, call `Snapshot.sendApplyNotifications()` after input or snapshotFlow never fires.
- Without `-record`, Roborazzi captures nothing and Robolectric never draws. `P15ImageDocTest.photoEditor*` waited for a load that starts on
  the first draw, so it failed in `scripts/check.sh` (already on 7879a55) and passed in CI. P38 fixed it: the test draws the page itself.

Chosen where the phase was open
- In Tháng (Đủ) a tap on a chip selects the day (16 dp is too small a target); chips there can only be picked up.
- Months always show 6 rows. Timed to-dos are 30-minute blocks on the hour grid. Dragging never turns a timed event into an all-day one.
- Invitations the user may not change count as read-only. A deleted event reaches the device calendar only after the undo time.
- Dropping a doc or folder into a folder has no Hoàn tác yet: the texts live in `strings.xml`, outside Touches.

Not tested: a real finger, haptics, and a real Google calendar (tests use a fake provider).

### Báo cáo
- Đã làm: Lịch vuốt theo tay ở cả ba kiểu xem; kéo thả sự kiện, việc và thư mục; khung việc của ngày; bảng sự kiện; tạo sự kiện bằng cách giữ giờ trống.
- Đã kiểm tra: test P37 (logic, cử chỉ Lịch, kéo thả Thư viện), `scripts/check.sh`, ảnh 360 dp và máy tính bảng ngang, CI 51693684625 xanh, bản 2.0.93.
- Chưa thử được: ngón tay thật, rung, Google Lịch thật.
- Tiếp theo: P39 · Học bằng chữ và băng che · Opus 5.6 · low.
