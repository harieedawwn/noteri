Status: CLAIMED 13:54 UTC 2026-12-02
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
- [ ] Screenshots/previews of every widget at its default size, light + dark.
- [ ] Tests: heat level by days-away, ticker item ordering, month grid for 5- and 6-week months.
## Log
