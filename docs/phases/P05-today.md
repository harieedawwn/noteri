Status: CLAIMED 2026-11-30T22:57Z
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
- [x] Tests: calendar cursor mapping (all-day, multi-day, recurring), month grid, reminder scheduling math, card order.
- [x] Screenshots: Hôm nay light/dark with events + coloured days; no-permission state.
## Log
- Done: Room v2 (day_marks, todos, today_cards + MIGRATION_1_2), CalendarRepository (Instances read, event insert), week strip + day sheet,
  6 cards via CardRegistry, edit-layout mode (up/down/remove/add), reminders (AlarmManager exact→inexact, Xong / Nhắc lại 10 phút, reschedule on boot).
  Tests: TodayLogicTest (mapping all-day/multi-day/recurring, month grid, reminder math, card order); TodayScreenshotTest (light 1.3x, dark, no-permission). CI green.
- REMAINING (PARTIAL): long-press a card to enter edit mode and drag handles (now: "Sửa bố cục" link + up/down buttons); QuickNote handwriting (ink canvas, needs P04);
  optional "Nhắc lịch Google trong Noteri" toggle; snoozed alarms are not persisted across reboot; widgets use `todos`/`day_marks` later (P09).
- Gotchas: strings live in res/values/strings_today.xml (avoids merge conflicts with other phases); Sizes tokens added for card dims; DesignRulesTest bans raw dp outside core/design.
  Local `./gradlew testDebugUnitTest` hit 429 from Maven Central; use CI.
