Status: CLAIMED 2026-11-30T22:13Z
Needs: P03
Touches: app/src/main/java/vn/noteri/feature/today/**, app/src/main/java/vn/noteri/feature/reminders/**, app/src/main/java/vn/noteri/core/data/today/**, app/src/main/java/vn/noteri/core/data/db/AppDatabase.kt, app/src/main/AndroidManifest.xml (receivers only), app/src/test/**
Model: Sonnet 5.5 · medium — content provider, Room and cards from a precise spec and preview
Chain: no
Deploy: yes (calendar + notifications need the real phone) · Screenshots: ≤3
Read: docs/spec/today.md, docs/spec/update-and-permissions.md#reminders, docs/DESIGN.md, preview artboard Main (Hôm nay)

## Do
docs/spec/today.md in full: Hôm nay page, CalendarContract repo (read + add event), week strip with day colours, day sheet
(colour, note, task with time + reminder), card registry + cards, edit-layout mode, to-dos with dates, reminders via
AlarmManager with "Xong" / "Nhắc lại 10 phút" actions, reschedule on boot. Room tables + migration. Update release/notes.md.
## Done when
- [ ] Tests: calendar cursor mapping (all-day, multi-day, recurring), month grid, reminder scheduling math, card order.
- [ ] Screenshots: Hôm nay light/dark with events + coloured days; no-permission state.
## Log
