Status: TODO
Needs: P02
Touches: app/src/main/java/vn/noteri/feature/today/**, app/src/main/java/vn/noteri/core/data/db/AppDatabase.kt, app/src/main/java/vn/noteri/widget/**, app/src/main/java/vn/noteri/core/data/today/**, app/src/main/AndroidManifest.xml (permissions + widget receivers only), app/src/main/res/xml/**, app/src/test/**
Model: Sonnet 5.5 · medium — content provider + cards from a precise spec and an approved preview
Chain: no
Deploy: yes (calendar permission + widgets need the real phone) · Screenshots: ≤3
Read: docs/spec/today.md, docs/DESIGN.md, design preview "Hôm nay" page

## Do
docs/spec/today.md in full: Hôm nay page in the pager (replacing the placeholder), CalendarContract repository,
week strip, card registry + the six cards, edit-layout mode, add-event sheet, Glance widgets (4) with previews.
Room tables for Todo/QuickNote/Countdown/TodayCard (own DAO file; add the migration).
## Done when
- [ ] Tests: calendar cursor mapping (all-day, multi-day, recurring), card order persistence, todo toggle/undo.
- [ ] Screenshots: Hôm nay light/dark with events, and the no-permission state.
- [ ] Widgets appear in the launcher picker with previews (verify in report on device: "Chưa thử trên máy thật" if not).
## Log
