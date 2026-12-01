# Logo, launcher icon, animated intro, UI sounds

Preview canvas page "Logo và âm thanh": https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy (artboards LogoA, LogoB,
LogoC, Sounds). Sources in `assets-src/` (SVGs, sound sets, generator `tools/make_ui_kit.py`).

## Picks
- Logo: **PENDING** (user chooses A, B or C). Default if a phase must start without an answer: A.
- Sound set: **PENDING** (A "Gỗ ấm" or B "Thẻ giấy", may mix per slot). Default: A.

## Logo
All three keep the old app's backpack (same geometry: viewBox 512, body x147 y173 217×236 rx58, flap, straps, clasp,
front pocket with zip) with a sheet of paper sticking out. Accent per option:
- A "Nét mực xanh": terracotta bag (#C8643F / flap #A9502F, clasp #E9B44C, pocket #5F8E78), white paper, blue ink
  squiggle #2F4FD0. Icon background #EDE6DA (light), wordmark underline #2F4FD0.
- B "Bút chì vàng": navy bag (#33457A / #26365F), terracotta pocket, yellow pencil (#E9B44C, pink eraser #E58C8C) leaning
  on the paper. Icon background #1C1F26 (dark), underline #E9B44C.
- C "Vệt dạ quang": cream bag (#FBF3DC / #E6D8B8) on an ink-blue tile #2F4FD0, yellow highlighter stripe #FFD640 under
  the squiggle. Underline #FFD640.
Launcher icon: adaptive icon, foreground = the art scaled 1.22× around (256,262) inside the 66dp safe zone, background
= the icon colour; monochrome layer = single-colour silhouette (bag + paper) for themed icons. Vector drawables only.

## Animated intro (cold start only)
Timeline (ms): 0 disk scales 0.86→1 with fade · 0–560 bag drops 46dp + scale 0.86→1, spring (≈cubic .34,1.45,.64,1) ·
300–820 paper slides up 96 units from inside the bag · 640–1260 ink squiggle draws (path trim 0→1) · B: 420–1320 pencil
slides in from top-right, overshoots, settles · C: 1000–1420 highlighter scales X from 0 · 980–1400 wordmark "noteri"
fades up 10dp · 1150–1570 underline grows from left. Then exit: circular reveal (clip circle shrinking from the logo
centre, 450ms emphasized) into Home. Total ≤ 1.6s; tap anywhere skips; if data is ready earlier it still finishes the
current beat (no cut mid-stroke) but never waits for data longer than 2s.
Implementation: Android 12+ system splash shows the static icon on the bg colour for the shortest time
(`setKeepOnScreenCondition { false }`), then `IntroScreen` (Compose) draws the logo from `LogoPaths.kt` (paths converted
from the SVG, PathParser) with Animatable per part; squiggle via PathMeasure segment. Reduced motion / animator scale 0:
show the final frame for 300ms, crossfade to Home. Plays once per process start, never on returning from background.

## UI sounds
Slots (file → when): `ui_tap` any normal button · `ui_page` pager swipe settles on the other page, tab tap · `ui_open`
open a page/note (on the container-transform start) · `ui_close` back to the library · `ui_sheet` bottom sheet / ⋯ menu
opens · `ui_toggle` switches · `ui_tool` tool dock selection · `ui_success` to-do checked, export done, backup done ·
`ui_delete` delete (with the undo snackbar). Silent: typing, scrolling, drawing, sliders, the pager while dragging, keyboard.
Engine: `core/sound/UiSound.kt` with SoundPool (max 4 streams, USAGE_ASSISTANCE_SONIFICATION), loaded lazily after the
intro; per-slot 50ms rate limit; pitch ±3% random (rate 0.97–1.03); volume 0.6 of stream; respects the system "Touch
sounds" setting is NOT required, but the app setting "Âm thanh giao diện" (Settings → Giao diện, default on) and
Do-Not-Disturb/silent ringer mode (no sound when ringer is silent or vibrate). `Modifier.soundClick(UiSound.Tap)` helper
so composables opt in with one line. Files: res/raw/ui_*.ogg from `assets-src/sounds/<set>/` (44.1 kHz mono Vorbis q4,
each ≤ 300ms, loudness −25…−30 dB RMS, peaks ≤ −3 dBFS). Credits: Kenney (CC0) in assets/CREDITS.md.
