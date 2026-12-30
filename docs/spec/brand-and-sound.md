# Logo, launcher icon, intro, UI sounds

Sound set: **A "Gỗ ấm"** (picked); sources in `assets-src/`, generator `tools/make_ui_kit.py`.

## Logo: "Khối" (picked 2026-12-30; the backpack and every other candidate are out)
An N left standing in a square after two quarter discs are taken out. The light turns around the corner of each cut, from dawn (peach) through
sky to ink blue. Lettering next to it: "noteri", lowercase, Google Sans Flex bold.
- `assets-src/logo/khoi.py` writes every form: `ic_launcher_foreground.xml` and `ic_logo.xml` (vectors with sweep gradients, so edges are sharp
  at any size), `drawable-nodpi/ic_launcher_bg.webp` (only soft colour and shadow, nothing that could look blurred), `ic_launcher_monochrome.xml`
  (themed icon), `ic_notification.xml`, `khoi-1024.png`, `khoi-mono.svg`. Change numbers there, run it, never edit the outputs.
- App blue: `SignatureBlue` #243BB2 (docs/spec/v6/look.md). The icon's ground is brighter on purpose.
- The user wants no logo animation yet.

## Intro (cold start only, can be switched off in Cài đặt › Thư viện)
`IntroTimeline`: frame 0 = system splash (still mark on `icon_bg`), the name rises in, the blue contracts into the icon tile and fades over the
library: 1.24 s. Tap skips, "Giảm chuyển động" cross-fades. Once per process.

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
