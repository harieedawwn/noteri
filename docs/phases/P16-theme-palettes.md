Status: DONE
Needs: P14
Touches: app/src/main/java/vn/noteri/core/design/**, app/src/main/java/vn/noteri/feature/settings/**, app/src/main/java/vn/noteri/MainActivity.kt, app/src/main/java/vn/noteri/widget/WidgetTheme.kt, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · high — a token system change: every screen must stay readable (contrast tests) in ~30 palettes
Chain: no
Deploy: yes · Screenshots: ≤8
Read: docs/DESIGN.md (Tokens), legacy-web/js/01-core.js lines 28-33 (`TH`, `cuTh`, `THK`), feature/settings Giao diện page

## Why
User request 2026-12-01 (with screenshots of the old app): bring back "Nền xám" and the old theme palettes
(the grid of ~30 light/dark swatches + "Tự chọn màu" hue slider + "Độ đậm của sắc màu trên nền"). This overrides the
DESIGN.md note that the grey theme was dropped; update DESIGN.md Tokens with a "Theme palettes" paragraph.

## Do
1. `core/design/ThemePalettes.kt`: port legacy `TH` entries (butter, sky, mint, rose, peach, lilac, mono, aqua, matcha,
   stone, fog, ash, pebble, gray, + every dark entry) mapped onto our `NoteriColors` roles
   (legacy order: bg, sf=surface, sa=surface2, ol=line, tx=ink, mu=ink2, pr=accent, pr2, on=onAccent, desk).
   Port `cuTh` (OKLCH generator) for "Tự chọn màu" with hue + strength + light/grey/dark (d = 0/2/1).
   Default stays the v2 neutral light/dark (current tokens); palettes are opt-in.
2. AppSettings: `palette: String` (id or "custom"), `customHue`, `customStrength`, `customBase` (Sáng/Xám/Tối).
   ThemeMode System/Light/Dark keeps working when palette = default.
3. Settings › Giao diện: swatch grid (5 per row at 360dp, each a mini card: accent pill + surface bar, selected = accent ring),
   then "Tự chọn màu" hue slider, three base chips Nền sáng / Nền xám / Nền tối, strength slider. Live preview.
4. Contrast test: every palette × (ink on bg, ink2 on surface, onAccent on accent) ≥ 4.5 (ink2 ≥ 3.0); fix any palette that fails.
5. Widgets: "Theo ứng dụng" widget palette follows the chosen palette.
6. Paper colours and page thumbnails never change with the palette (pages are paper).

## Done when
- [ ] Grey theme and all legacy palettes selectable, persisted, applied without restart; contrast test green.
- [ ] Screenshots: library + settings in gray, butter, one dark palette, custom hue; 360dp, font 1.3.
## Log

- 2026-12-02 manager: superseded by P23 (settings v3 + themes). Do not run.
