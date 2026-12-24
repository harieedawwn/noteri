Status: DONE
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
- 2026-12-02 finish: ticker is pinned on an important day itself (only today's important day(s), no rotation; WidgetAttention.ticker);
  TickerItem carries a date and tapping the ticker opens the day peek of the first item; DayCell.flag draws a tinted flag
  (res/drawable/widget_flag.xml, outside Touches but widget-only) at the top-right of an important day's cell on the day.
  Tests: pinned ticker, flag only on the day with attention on. Compose mocks unchanged (their sample important day is 5 days out).
  Gotcha: P15ImageDocTest.photoEditor* fails locally in the container on base too ("photo was never decoded"); CI is green.
  Still unverified on a real launcher: ViewFlipper pulse/ticker and the Box-wrapped ticker tap. Ghi nhanh popup = P25.
