Status: CLAIMED 2026-12-02 10:49 UTC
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
- [ ] Screenshots of the 4 views light + dark match CalendarV3 (5–6 week months, long Vietnamese titles in cells).
- [ ] Parser, migration and month-grid tests green.
## Log
