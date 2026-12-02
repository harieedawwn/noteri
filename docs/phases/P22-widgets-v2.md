Status: CLAIMED 2026-12-02 14:23 UTC
Needs: P19
Touches: app/src/main/java/vn/noteri/widget/**, app/src/main/res/{xml,layout}/**, app/src/main/AndroidManifest.xml (widget receivers only), app/src/test/**, release/**
Model: Sonnet 5.5 · medium — Glance limits are known; RemoteViews ViewFlipper pattern is specified
Chain: no
Deploy: yes · Screenshots: ≤5
Read: docs/spec/v3/widgets-v2.md (all), docs/spec/widgets.md, preview artboards WidgetsV3 + WidgetsV3b

## Do
All widgets in widgets-v2.md: month hero widget with ticker + attention (heat, pulse frames, pinned ticker), week,
mini calendar, countdown list, today tasks (checkable), timetable, quick note → quick capture stub (P25 fills the popup),
per-widget style additions, day peek popup. Update release/notes.md.
## Done when
- [x] Screenshots/previews of every widget at its default size, light + dark.
- [x] Tests: heat level by days-away, ticker item ordering, month grid for 5- and 6-week months.
## Log
- Done: month widget (ticker via RemoteViews ViewFlipper, heat by days-away, ring + 2-frame pulse flipper, week numbers, week start, attention toggle), Lịch nhỏ, Thời khoá biểu, Ghi nhanh (tap -> noteri://capture stub, opens app), style toggles in config, Compose mocks, WidgetV2Test, widgets-v2 screenshots. Week widget honours week start. "Việc hôm nay" = existing Hôm nay (Agenda) widget with checkable to-dos.
- Remaining (PARTIAL): theme choice "Trong suốt/Theo máy" already via WidgetBg; ticker tap and pinned-today ticker behaviour not special-cased; cell "flag icon" on the day itself not drawn; Ghi nhanh popup belongs to P25. Pulse/ticker (RemoteViews) are unverified on a real launcher.
