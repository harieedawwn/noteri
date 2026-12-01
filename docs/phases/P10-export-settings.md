Status: CLAIMED 04:16Z 2026-12-01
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
- [~] Exported PDF keeps page sizes and vector ink (test); palette contrast tests ≥ 4.5:1; screenshots of Settings light/dark.
## Log

- Export: `feature/export/` (ExportPlan pure scope/frame logic, PageExporter PDF via PdfDocument + PNG/ZIP via PageRenderer, ExportSheet). Opened from editor ⋯ menu "Xuất PDF hoặc ảnh" (small edits in EditorScreen/EditorChrome/EditorViewModel, outside Touches).
- Settings: Giao diện (accent presets + custom hue via `core/design/AccentPalette`, contrast ≥ 4.5 tested for 72 hues × 2 themes), Thư viện, Viết và vẽ, Hôm nay, Widget (count of placed), Ứng dụng (Gửi báo lỗi copies diagnostics). Keep-screen-on wired in EditorHost.
- Gotcha: Robolectric's PdfDocument is a stub on SDK 36, so the byte-level PDF test is skipped there; page sizes are tested at plan level. Real PDF vector ink unverified on device.
- PARTIAL, remaining: prefs stored but not yet read by consumers: showRecent (library), weekStartsMonday (Today WeekStrip), defaultReminderMin (reminders), noteTypingFirst (note editor). Widget row only shows the count (P09 owns the config). Export entry only from the editor.