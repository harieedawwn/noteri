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
  Calendar and pretty widgets (in-app and home screen).

## Decisions
- No Rust: Ink (androidx.ink) already has a native core; Rust adds NDK/JNI cost for no gain here.
- Google Calendar through CalendarContract (no OAuth/API key). Glance for widgets.
- New app id `vn.noteri.android` so it installs next to the old app; user moves data via old app's .noteri backup → "Nhập từ bản cũ".
- Glass UI dropped (perf + dated look). MIDI→WAV dropped (INBOX optional).
- Signing: committed dev keystore ci/noteri-dev.keystore. Fine for sideloading.

## Pending user tasks (remind them)
1. Keystore thật: only needed before publishing to Google Play. Switching keys later means uninstall + restore
   from backup once. Remind the user at P09.
2. Allow Claude Code network domains (see CLAUDE.md) so executors can build and screenshot locally.

## Next
Run phases in order: P01 → P02 → (P03 ∥ P04) → (P05 ∥ P06 ∥ P07, at most 2 at once) → P08 → P09.
