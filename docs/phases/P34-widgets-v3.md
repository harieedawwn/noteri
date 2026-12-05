Status: CLAIMED 2026-12-05T21:06Z
Needs: P33
Touches: app/src/main/java/vn/noteri/widget/**, res/xml/widget_*.xml, res/layout/widget_preview_*.xml, res/values/strings.xml, nav/NoteriNavHost.kt (today deep link only), HomeScreen.kt (initial tab only), app/src/test/**
Model: Sonnet 5.5 · high — Glance limits at many sizes and launchers; looks are pinned by the canvas artboards
Chain: no
Deploy: yes · Screenshots: ≤10
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §I.11, P27 file (remaining Do 2), docs/spec/v3/widgets-v2.md, canvas artboards WidgetsV3/WidgetsV3b; load skill art-direction

## Do
1. Resize (§I.11): remove every `maxResizeWidth/Height`; `SizeMode.Responsive` with 3–4 breakpoints per widget; read
   `LocalSize.current`; text and columns grow with the box (no hard-coded 96dp/40sp/34sp).
2. Fixes: `noteri://today` opens the Lịch tab; WidgetUpdater listens to timetable and day marks; calendar changes
   refresh widgets; Week labels and attention honoured; Mini calendar shows heat/flag; config shows only options that
   apply to the kind; QUICK/FOLDER get size/accent options; Page widget clamps page and resets on doc change; colours
   from the current Look (P23) and Dịu tone; month/mini use one `eventsBetween` call.
3. Identity per widget, as in the report's list and the artboards: QuickNote actions + latest note; Agenda events vs
   to-dos/overdue with 44dp check targets and a "+"; Countdown progress by urgency; Timetable current period + time to
   next; Month/Week/Mini more labels when larger; Page sharp at any size; Folder keeps the pocket shape.
4. P27 remainder: week widget v2 (dividers, ring on today, up to 3 events/day, "+n").
5. Distinct picker previews per widget (`widget_preview_*.xml`).

## Done when
- [ ] Screenshot of every widget at its smallest, a medium and a full-width size, light and dark.
- [ ] Mark P27 DONE in its file with a pointer here.

## Log
