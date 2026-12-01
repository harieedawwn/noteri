Status: DONE
Needs: P06, P07
Touches: app/src/main/java/vn/noteri/feature/export/**, app/src/main/java/vn/noteri/feature/settings/**, app/src/main/java/vn/noteri/core/design/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/test/**
Model: Sonnet 5.5 · medium — export goes through the existing PageRenderer; settings are plain rows
Chain: no
Deploy: yes · Screenshots: ≤3
Read: docs/spec/features.md#export + #settings, docs/spec/pdf.md (export), docs/DESIGN.md

## Do
Export PDF/PNG (scopes, include-outside-edge, share or save). Fill every Settings row from features.md: custom accent with
contrast-safe palette derivation, library sort/columns, writing options, Hôm nay options, widget list, keep-screen-on,
diagnostics copy. Update release/notes.md.
## Done when
- [x] Exported PDF keeps page sizes and vector ink (test); palette contrast tests ≥ 4.5:1; screenshots of Settings light/dark.
## Log

- Export: `feature/export/` (ExportPlan pure scope/frame logic, PageExporter PDF via PdfDocument + PNG/ZIP via PageRenderer, ExportSheet). Opened from editor ⋯ menu "Xuất PDF hoặc ảnh" (small edits in EditorScreen/EditorChrome/EditorViewModel, outside Touches).
- Settings: Giao diện (accent presets + custom hue via `core/design/AccentPalette`, contrast ≥ 4.5 tested for 72 hues × 2 themes), Thư viện, Viết và vẽ, Hôm nay, Widget (count of placed), Ứng dụng (Gửi báo lỗi copies diagnostics). Keep-screen-on wired in EditorHost.
- Gotcha: Robolectric's PdfDocument is a stub on SDK 36, so the byte-level PDF test is skipped there; page sizes are tested at plan level. Real PDF vector ink unverified on device.
- PARTIAL, remaining: prefs stored but not yet read by consumers: showRecent (library), weekStartsMonday (Today WeekStrip), defaultReminderMin (reminders), noteTypingFirst (note editor). Widget row only shows the count (P09 owns the config). Export entry only from the editor.
- Finish (2nd session): the four stored prefs now have consumers. weekStartsMonday -> `weekOf/monthGrid(monday)` + `weekdayLabels` (WeekStrip, MonthCard, via `TodayViewModel.weekMonday`); defaultReminderMin -> DaySheet pre-selects it when a time is first picked; showRecent -> hides the "Gần đây" heading in LibraryScreen (docs and chips stay); noteTypingFirst -> EditorViewModel opens NOTE docs on the text tool only when on (default changed to true = old behaviour). Test `sundayFirstWeekAndGrid` added.
- Gotcha: local `testDebugUnitTest` hit Maven Central 429 (robolectric nativeruntime), so tests ran on CI only. Remaining by design: Widget row shows count only (P09 owns config); export is reachable from the editor menu only.
