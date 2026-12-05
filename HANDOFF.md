# HANDOFF (manager notes, English for AIs; user talks Vietnamese)

## Context
Rewrite of the old NOTERI web/Capacitor app (legacy-web/) as a native Kotlin + Jetpack Compose app. The GitHub repo
started empty on 2026-12-01; the manager set up docs, design tokens, CI, keystore and phases P01–P09.
Design preview (approved direction, iterate there first for UI questions): https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy

## User likes / dislikes
- Wants: beautiful, cute, creative UI; smooth 120Hz animation; fast PDF; high-quality drawing; few heavy-model runs
  but no cheap-looking result; code easy for AIs to extend later.
- Uses GitHub Actions for builds (never ask them to build locally). Lazy about keystores: remind, don't block.
- New features asked: pen touch offset calibration; swipe right from home to a calendar + notes page with Google
  Calendar; many adjustable home-screen widgets (page on home screen with opacity/border, tap = popup zoom, week/month
  with per-day colours, reminders); in-app update dialog like their music app (download → install states);
  ask all permissions on first launch.
- 2026-12-01 feedback on preview v1: wants Apple-Music-like "expensive", clean UI; extra header buttons into Settings;
  library items must show real page previews (not covers); folders like their old pocket design with pages peeking.
  Their current usage: subject folders (Toán, Hoá, Lý, Sinh, Sử, Văn) full of formula pages and quick notes.

## Decisions
- No Rust: Ink (androidx.ink) already has a native core; Rust adds NDK/JNI cost for no gain here.
- Google Calendar through CalendarContract (no OAuth/API key). Glance for widgets.
- New app id `vn.noteri.android` so it installs next to the old app; user moves data via old app's .noteri backup → "Nhập từ bản cũ".
- Blur allowed only on floating chrome (tab bar, +, dock, dialogs) with opaque fallback. MIDI→WAV dropped (INBOX optional).
- Network used only for the update check (GitHub release update.json).
- Signing: committed dev keystore ci/noteri-dev.keystore. Fine for sideloading.

## Pending user tasks (remind them)
1. Keystore thật: only needed before publishing to Google Play. Switching keys later means uninstall + restore
   from backup once. Remind the user at P09.
2. Allow Claude Code network domains (see CLAUDE.md) so executors can build and screenshot locally.

## Next (2026-12-02, v3 overhaul)
User tested P01–P16: likes the low ink latency, the smart pen offset and that their handwriting looks nice — KEEP these.
16 requests (Vietnamese) → specs in docs/spec/v3/, preview canvas page "v3: nâng cấp toàn diện", phases P17–P26.
Order: P17 → … → P27 done. v4 (QA report, docs/spec/v4/README.md): P28–P35 all DONE (2026-12-05); per-item status in the
P35 Log. No phase is TODO now: the next work comes from docs/INBOX.md or new user requests (manager plans P36+).
Root causes already found (fixes.md, ink-quality.md, motion.md): undo scrolls the camera; calibration path never
breaks between strokes; sounds use the ring stream and skip when the phone is silent; page ink is one capped bitmap
(pixelated zoom); highlighter multiplies against a transparent layer on PDF/image pages; the editor surface cannot be
transformed in shared-bounds transitions and the arrow back uses a different path than system back.
The user explicitly asked the manager to explore the old app thoroughly; findings appended to docs/spec/legacy-behaviour.md.

## Earlier notes
State 2026-12-01 (P14 done): P01–P15 DONE. Next: P16 theme palettes. Compose stability: `app/compose_stability.conf`
marks java.time stable; `./gradlew compileDebugKotlin -PcomposeReports` writes reports to app/build/compose_reports.
Baseline profile skipped (no emulator CI job yet). Keystore: still the dev key; only matters before Google Play.

State 2026-12-01 (P14): P01–P15 DONE. Next: P16 theme palettes (user asked for "Nền xám" + old palettes back; overrides the
"intentionally dropped" note). User also asked for "more features if possible" without naming any: ask, or pick from INBOX.
Keystore: still the dev key; only matters before Google Play.

State 2026-12-01 (later): P01–P08 DONE, P10 PARTIAL (prefs not yet read by consumers), P09 TODO.
New phases: P11 legacy parity (gaps in docs/spec/legacy-behaviour.md), P12 logo + animated intro + UI sounds
(user picks logo A/B/C and sound set A/B in the canvas page "Logo và âm thanh"; record picks in docs/spec/brand-and-sound.md),
P13 folders/settings/calibration fixes, P14 polish (Opus). Order: (P09 ∥ P10 rest) → (P11 ∥ P12) → P13 → P14.
Picks 2026-12-01: logo C without ink/highlighter (plain lightly ruled paper), sound set A. User finds settings messy,
folders broken, calibration unclear → P13.
User wants: warm, short, satisfying UI sounds incl. a card-like sound on transitions; logo like the old backpack with an accent;
animated logo at launch.
