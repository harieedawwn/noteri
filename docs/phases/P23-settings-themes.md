Status: DONE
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
- [x] Screenshots: settings home light/dim/dark, Giao diện page, Cử chỉ page, Viết và vẽ page.
- [x] Contrast test over 12 palettes × 3 modes + hue slider extremes passes.
## Log
- Done: live bento home (8 tiles, tile -> page shared-bounds transform, circular theme reveal from the tap point), search with
  diacritic-insensitive matching + row flash (`SettingsIndex`, `LocalHighlight`), pages Look / Write / Gestures / Today / Sound /
  Widget / Backup / App (preview header + <= 6 controls, advanced under "Thêm"; Library items live under Look > Thêm).
- Themes: `core/design/Palettes.kt` (12 palettes + pure hue, tones Light/Dim/Dark, colours generated and nudged until text >= 4.5:1),
  `DeskBonus.kt` (6 faint desk patterns, alpha 7%, drawn by `Modifier.desk()` inside LargeTitle scaffolds), `ThemeRepository`
  (`core/data/settings`) is the single API: `ThemeRepository.look(prefs, systemDark)` / `flow(ctx, settings)` / `current(...)`.
- Storage: Dịu = `theme=Dark` + `theme_dim=true` so older readers (widgets) treat it as dark; new keys palette / palette_hue /
  palette_strength. `AppPrefs.mode` is the 4-way view. Old accent picker removed (accentIndex still read by WidgetTheme).
- Gestures page reuses MultiTapDetector + GestureEngine for the test pad; map written through `InkPrefs.setGestureMap`.
- Tests: `P23ThemeTest` (12 palettes x 3 tones + hue/strength sweep, bonus contrast), `P23ScreenshotTest` (7 shots).
- Gotchas: the contrast test found real defects in the old tokens, fixed: LightColors.ink2 #6B6F78 -> #60646D (4.2:1 on surface2),
  danger #C2412D -> #B93B28; DESIGN.md updated. P15ImageDocTest.photoEditor* fail in this container even on clean main
  ("photo was never decoded"); CI is green, not related.
- For P22 / later: widgets still use `WidgetTheme` (old accent seed). To follow the app palette, call
  `ThemeRepository.look(prefs, systemDark)` and pass `look = ` to NoteriTheme (new optional parameter). I did not touch widget/**.
- Not built: real animated "stacked widgets" and backup ring are static drawings; "Tự động mỗi tuần" backup line waits for P25.

