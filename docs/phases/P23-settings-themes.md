Status: CLAIMED 13:55 UTC 2026-12-02
Needs: P20
Touches: app/src/main/java/vn/noteri/feature/settings/**, app/src/main/java/vn/noteri/core/design/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/main/res/values/strings.xml, app/src/test/**, release/**
Model: Sonnet 5.5 · high — a new settings concept + 12 palettes × 3 modes that must all pass contrast
Chain: no
Deploy: yes · Screenshots: ≤6
Read: docs/spec/v3/settings-themes.md (all), docs/DESIGN.md, preview artboards SettingsV3 + Gestures + Palettes

## Do
Live-bento settings home with tile → page container transform, settings search, all sub-pages rebuilt (preview on top,
few controls), Dịu mode, 12 palettes with bonuses + pure-hue slider + strength slider (contrast tests for every combo),
Gestures page wired to the P20 engine, palettes exposed through one `ThemeRepository` API that widgets read.
Do NOT edit widget/** (P22 owns it). Update release/notes.md.
## Done when
- [ ] Screenshots: settings home light/dim/dark, Giao diện page, Cử chỉ page, Viết và vẽ page.
- [ ] Contrast test over 12 palettes × 3 modes + hue slider extremes passes.
## Log
