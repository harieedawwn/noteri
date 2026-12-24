# Noteri (Android, Kotlin + Jetpack Compose)

> New chat with only the repo link? Read `HANDOFF.md` first (state, user, lessons, next steps).

Handwriting notebook app for phones/tablets: notebooks with ink, PDF annotation, sticky notes, mind maps,
audio, plus a "Hôm nay" page (Google Calendar via the device calendar, to-dos, quick notes, widgets).
A rewrite of the old web/Capacitor app kept in `legacy-web/` (reference only, never built or shipped).
UI language: Vietnamese. Code, comments, docs for AIs: English.

## Builds happen on GitHub Actions
- The user does NOT build locally and has no Android Studio. Never tell them to install tools or run Gradle.
- Every push to `main` runs `.github/workflows/android.yml`: build, unit tests, screenshot tests (artifact `screenshots`).
- A commit message containing `[deploy]` (or a manual run) also publishes the signed APK to the fixed link
  https://github.com/harieedawwn/noteri/releases/download/app/Noteri.apk (installs over the previous build) plus
  `update.json`, which makes installed apps show the "Có bản cập nhật" dialog.
- Every `[deploy]` commit MUST rewrite `release/notes.md`: ≤ 5 short Vietnamese lines, one user-visible change each
  (no jargon). Optional `release/hero.png` (a screenshot collage) shows as the dialog image.
- Signing uses `ci/noteri-dev.keystore` (dev key, password `noteri-dev`, alias `noteri`). A real release key
  is a pending user task (see HANDOFF.md); do not change the key, or installed builds stop updating.

## Building inside a Claude Code session
1. `bash tools/setup-android.sh` (installs the Android SDK into ~/android-sdk if missing; needs network to
   dl.google.com, maven.google.com, repo.maven.apache.org, plugins.gradle.org, services.gradle.org).
2. `./gradlew -q assembleDebug testDebugUnitTest` ; screenshots: `./gradlew -q recordRoborazziDebug`
   then view PNGs under `app/build/outputs/roborazzi/` (this is how you "look at" the UI).
3. If the network is blocked: push, then `gh run list -L 3` / `gh run view <id> --log-failed` and
   `gh run download <id> -n screenshots`. Never leave main red: fix or revert before finishing.

## HTTP 429 (rate limit) in Claude Code sessions
- Cause: the session's network proxy limits requests per repo/host. Many dependency downloads at once, several sessions
  in parallel, or retry loops trigger it. It is not a bug in the code.
- The environment setup script (`tools/claude-setup.sh`) pre-downloads the SDK and all dependencies. So ALWAYS build with
  `./gradlew --offline ...` first. Only if it fails with a missing artifact (you added a dependency), run that one build
  online, then go back to --offline. Retries with backoff are set in gradle.properties.
- Batch checks: one Gradle call with several tasks instead of many calls. Watching CI: `gh run watch <id> --interval 60`
  or `sleep 60` between `gh run view` calls.
  If 429 persists: stop local builds, push and let GitHub Actions build (it has no such limit), read logs with `gh`.
- Git: never run git network commands in parallel (max 2 at once per repo). On a 429: wait 10s, retry ONCE, then continue.
- Never loop retries; never start subagents just to retry.

## Stack (pinned in gradle/libs.versions.toml)
AGP 9.2.x (built-in Kotlin, no kotlin-android plugin) · Gradle 9.4.1 · compileSdk 37 · minSdk 28 ·
Compose BOM 2026.08+ · androidx.ink 1.0.0 · androidx.pdf (beta) with PdfRenderer fallback · Room (KSP) ·
DataStore · Glance widgets · Roborazzi screenshot tests. No DI framework: `AppContainer` holds singletons.
No Rust/NDK of our own (Ink already has a native core). No API keys: calendar = CalendarContract. The only network calls
are the update check (docs/spec/update-and-permissions.md) and, after the user agrees on the consent sheet, the one-time
ML Kit handwriting model download (~20 MB, P25).

## Code map (package `vn.noteri`, app/src/main/java/vn/noteri/)
- `App.kt`, `MainActivity.kt`, `AppContainer.kt`, `nav/` routes + transitions
- `core/design/` tokens (Color, Type, Dimens, Motion), `components/` shared UI. Never hardcode colors/dp/durations elsewhere.
- `core/model/` plain immutable data (Doc, Folder, Page, Stroke refs, PageObject sealed types)
- `core/data/` Room db, DAOs, `files/` doc storage, `settings/` DataStore
- `feature/library/` home grid, folders, search, drag
- `feature/calendar/` Lịch tab (Ngày/Tuần/Tháng, quick add, timetable) — replaces `feature/today/` in P19
- `feature/editor/` `canvas/` render (RenderNode layers), `input/` pointer pipeline, pen offset, smoothing, `MultiTapDetector`, `tools/`, `objects/` (mind map), `select/`
- `feature/pdf/` PDF render, tiles, cache · `feature/calibrate/` pen offset screen
- `feature/audio/` · `feature/backup/` (+ `legacy/` importer for old .noteri, `auto/` weekly SAF backup)
- `feature/recognize/` ML Kit handwriting → FTS4 `page_text` · `feature/capture/` quick-capture popup + QS tile
- `feature/export/`
- `feature/settings/` · `feature/update/` update check + install · `feature/onboarding/` first-run permissions
- `feature/reminders/` alarms + notifications · `widget/` Glance widgets, config activity, `peek/` popup viewer
- `feature/intro/` animated logo on cold start · `core/sound/` UI sounds (SoundPool) · logo/sound sources in `assets-src/`

## Hard rules
- Files ≤ ~300 lines, one purpose each. New card/tool/object type = 1 file + 1 registry line.
- All user-facing strings in `res/values/strings.xml` (Vietnamese). Dates/numbers in vi-VN format.
- Draw loop and pointer handlers allocate nothing per frame; heavy work off the main thread.
- Animations: only transform/alpha/clip; durations and easings from `core/design/Motion.kt`; respect
  the "Giảm chuyển động" setting and system animator scale.
- Data writes are atomic (temp file + rename). Never lose ink: autosave debounced 1s + on pause.
- Blur only on floating chrome via `Modifier.material()` (core/design), with the opaque fallback; never on content.
  No gradients except those in docs/DESIGN.md, no emoji in UI, no ALL-CAPS section labels.

## Docs
- Phases: `docs/phases/P*.md` (status + spec + log). Bugs/wishes from the user: `docs/INBOX.md`.
- v4 fixes (QA report): `docs/spec/v4/README.md`. v3 overhaul specs: `docs/spec/v3/` (start at README.md). Look and motion: `docs/DESIGN.md` (locked). Old app behaviour: `docs/spec/legacy-behaviour.md`. Specs: `docs/spec/*.md`. Research findings: `docs/spec/notes.md`.
- Design preview (v2, Apple-Music-like): https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy — compare your screenshots with it.

## Compact instructions
Keep: current phase id + its Done-when, files touched, failing build/test output, user decisions. Drop: file dumps, old logs.
