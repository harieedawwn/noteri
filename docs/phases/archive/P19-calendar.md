Status: DONE
Needs: P17
Touches: app/src/main/java/vn/noteri/feature/today/**, app/src/main/java/vn/noteri/feature/calendar/**, app/src/main/java/vn/noteri/core/data/today/**, app/src/main/java/vn/noteri/core/data/db/**, app/src/main/java/vn/noteri/feature/reminders/**, app/src/main/java/vn/noteri/nav/home/**, app/src/main/res/values/strings.xml, app/src/test/**, release/**
Model: Sonnet 5.5 · high — four calendar views, NL date parser and data migration: many edge cases
Chain: no
Deploy: yes · Screenshots: ≤5
Read: docs/spec/v3/calendar.md (all), docs/spec/today.md#data, preview artboard CalendarV3

## Do
Replace the Hôm nay page with `feature/calendar/` (move what is reusable; delete the card system): Ngày/Tuần/Tháng views,
month Đủ/Gọn, pinch between views, swipe periods, day sheet, important days, quick add with `NlDateParser` (≥ 40 test
phrases), timetable editor + display, reminders wired. Room migration with test. Update release/notes.md.
## Done when
- [x] Screenshots of the 4 views light + dark match CalendarV3 (5–6 week months, long Vietnamese titles in cells).
- [x] Parser, migration and month-grid tests green.
## Log
2026-12-02 (P19): tab "Lịch" replaces "Hôm nay" (`feature/calendar/`, 15 files, all <= 300 lines). Card system UI deleted; `TodayCard` entity/DAO/`CardType`
  kept only because backup and the Countdown widget still read them (P22 can drop them). `feature/today/` now holds just shared helpers (TodayUi, TodayLogic).
- Data: Room v5 (`MIGRATION_4_5`: `day_marks.important`, new `timetable_slots`), schema 5.json committed, `CalendarMigrationTest` builds a real v4 db from 4.json and migrates it.
  Backup `MarkDto` got `important` (default false); timetable is NOT in backups yet.
- `NlDateParser` (63 phrase tests): folded-diacritics matching with spans mapped back to the original; "sáng/mốt/đêm/tối" and a capital "Mai" are checked against the
  original spelling so "sang Mỹ", "tôi" and "cô Mai" are not read as dates. A time already past today (with `nowMinutes`) rolls to tomorrow.
- Views: Đủ/Gọn month, Tuần, Ngày; swipe = period (AnimatedContent slide), pinch = view (zoom from the pinched day, via `CalendarGestures.kt`), month style remembered in
  `CalendarPrefs` (SharedPreferences, so settings DataStore was not touched). Swipe on the calendar body is taken by the calendar, so the tab swipe back to Thư viện only
  works from the header; the tab bar still works.
- Quick add: event (Google calendar, with reminder row) when it has a time/all-day and a writable calendar, otherwise a to-do; "quan trọng" flags the day.
- Timetable editor is a sheet (weekday pills + lesson list + form), opened from the header button. NOT done: entry under Settings -> Lịch (settings is P23's area) and a
  periods x weekdays grid; the timetable widget (P22) should read `repo.timetable`. Lessons show as faint blocks in Ngày/Tuần.
- Gotchas: `CalendarDims.kt` lives in core/design (DesignRulesTest bans raw dp elsewhere); strings in new `strings_calendar.xml`; `NoteriNavHost` lost the unused
  `LocalOpenDoc`; `P15ImageDocTest.photoEditor*` fails in this sandbox even on a clean main (photo never decoded), unrelated.
- Screenshots (8, w360 h800, font 1.3 light / 1.0 dark): `cal-{month,compact,week,day}-{light,dark}.png`.
