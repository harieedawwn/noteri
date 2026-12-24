Status: DONE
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
- [x] Screenshot of every widget at its smallest, a medium and a full-width size, light and dark (6 images, Compose copies).
- [x] Mark P27 DONE in its file with a pointer here (it already was DONE; Do 2 is here).

## Log
- 2026-12-05: all of Do 1-5 done. `maxResize*` removed from the 10 info XMLs (minResize lowered); Glance widgets use
  `responsive(cols to rows ...)` breakpoints (WidgetLayout.kt) and read `LocalSize`; Page/Sticky use `SizeMode.Exact`.
  `noteri://today` -> pendingAction "today" -> HomeScreen scrolls to the Lịch tab. WidgetUpdater also watches timetable,
  day marks and the device calendar (ContentObserver). Month/Mini use one `eventsBetween` + one day-marks range query.
  Palette comes from the app Look + Dịu (`Context.widgetPalette`). Config shows week-start/attention only for Month/Week/Mini,
  Quick gets size+accent, Folder size only (it has no accent to tint), page `+` is clamped, changing the doc resets the page.
  Identity: Quick (write/record/todo + latest quick note), Agenda (events / to-dos / overdue, 44dp targets, "+"),
  Countdown (urgency colour + bar), Timetable (running period + time left / next), Week v2 (dividers, ring on today,
  heat fill, up to 6 events by height, "+n"), Folder (pages peeking), Mini (heat fill + flag ring), distinct picker previews.
- User request mid-session: month/week must show task content in full. Week events wrap to 2 lines when the box is >= 180dp
  and show up to 6 per day; Month cells use their free height as text lines (few labels wrap, the rest count as "+n");
  the day popup (DayPeekActivity) no longer truncates titles and shows time and place.
- Gotchas: Glance cannot render off-device (`compose` is not public in 1.2.0), so the screenshots are the Compose copies
  (WidgetMock/WidgetMockV3), which must be kept in step by hand. WidgetDims got d14/d44. P15ImageDocTest.photoEditor* fail on
  main without this change too ("photo was never decoded"); not touched. Not checked on a real launcher: resize feel,
  Exact vs Responsive picking on HyperOS, tap on empty widgets.
