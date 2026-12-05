Status: CLAIMED 14:37 UTC 2026-12-05
Needs: P27
Touches: app/src/main/java/vn/noteri/core/data/today/**, feature/calendar/** (not layout sizes), feature/settings/MiscPages.kt and a new calendar settings page, feature/onboarding/**, feature/reminders/**, AndroidManifest.xml (receiver actions), res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · medium — clear CalendarContract and permission work against an exact spec
Chain: ok
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §I.12, §I.13, §II.16

## Do
1. Accounts (§I.12): read ACCOUNT_NAME/TYPE, display name, IS_PRIMARY, VISIBLE; prefs for shown calendars and the default
   calendar for new events. Settings → Lịch page: accounts grouped, a switch per calendar, default calendar picker.
   Lịch header: a small account chip that opens the same picker. Chips in AddEventSheet show the account when names repeat.
   One query per range (`eventsBetween` with the calendar filter); skip cancelled and declined events.
2. Calendar bugs (§I.12): `canWriteEvents` from the real permission; QuickAddBar gets `canWrite()`; check WRITE_CALENDAR;
   default reminder passed on create; failures show a short message.
3. Permissions screen (§I.13): when everything is granted, Settings shows "Đã cấp đủ quyền" and first run shows
   "Bắt đầu sử dụng"; single rows request only their own permission; permanently denied → app details settings;
   `startActivity` wrapped in runCatching; state refreshes on resume.
4. Reminders (§II.16): goAsync in RescheduleReceiver, manifest actions for exact-alarm permission change and package
   replaced, reschedule all when the default lead time changes. Calendar day/week/month swipe does not fight the tab pager.

## Done when
- [ ] Tests with a fake ContentProvider holding two Google accounts with same-named calendars.
- [ ] Screenshots: calendar settings page, permissions screen all-granted (settings and first-run variants).

## Log
