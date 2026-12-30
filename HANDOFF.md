# HANDOFF — read this first (state 2026-12-30)

If you are a new chat and the user only sent the repo link: you are the **manager** for this project. Read this file,
then `CLAUDE.md`, then `docs/INBOX.md`. Do not re-plan finished work. Talk to the user in Vietnamese, short, tables
for comparisons; write files for AIs in English. If a phase prompt brought you here instead, you are an **executor**:
follow `docs/EXECUTOR.md` and the phase file, nothing else.

## 1. What this is
Noteri: a handwriting notebook app for Android phones/tablets (Kotlin + Jetpack Compose), a native rewrite of the user's
old web/Capacitor app (`legacy-web/`, reference only). Features: notebooks with ink, PDF annotation, sticky notes, text,
images, mind maps, audio recorder, smart highlighter, pen offset calibration, Lịch tab (Google Calendar through the
device calendar, to-dos, important days, timetable), text documents to study by typing, tape over pages, quick capture, handwriting search (ML Kit), 10 Glance widgets,
in-app update, UI sounds, animated logo intro, themes (Sáng/Dịu/Tối/Theo máy + 12 palettes + pure hue).

## 2. State
- P01–P35 are DONE (archived in `docs/phases/archive/`, not needed for new work). CI on `main` builds and tests every push.
- **v5** (user feedback 2026-12-25: lag on first screen and with a few docs, inconsistent calendar, stiff toolbar, pen offset
  drifts with the grip, wants study by typing). Principles: `docs/spec/v5/principles.md`.
  - P36 (done by the manager, no phase file): cover cache in memory, covers no longer rendered twice when a page closes, at most 2 renders at
    once, stable callbacks (one changed doc = one recomposed cell), preferences known before the first frame, dropped order held
    until saved, reorder keeps other docs in place, moving a doc no longer counts as editing, intro waits for the library's first
    frame, widgets refresh only after the app leaves the screen, wildcard baseline profile (`app/src/main/baseline-prof.txt`).
  - P37 calendar + library drag, P38 dock + pen offset v2, P39 text docs + tape: DONE, not yet confirmed on a real device.

- **v6** (user feedback 2026-12-30, built by the manager with workers, specs in `docs/spec/v6/`): solid-icon dock with the cursor as its only handle,
  new icon family and 95 subject icons, foldable library, own cover per kind, typed quick notes with reminders, contents / page marks / links between notes,
  school, exam and IELTS papers, tappable answer sheets, per-page paper, joined pages, live paper preview, signature blue and desk backdrop, settings search with
  suggestions, widgets rebuilt (exact size, small text, day colours always shown), back gesture no longer shrinks the page to 70 %, double-tap zoom removed.

### Not yet confirmed on a real device (ask the user about these first)
- All of v6 above: it was checked by unit tests and rendered screenshots only. First: quick note speed from the tile, dragging the dock by the cursor,
  bubbles under the finger, widgets on the launcher (HyperOS/One UI), the backdrop's cost while scrolling.
- P36: first start, scrolling the library, closing a page, dragging a note to a new place.
- Whether the user's pen reports tilt (decides which half of `docs/spec/v5/pen-offset.md` matters for them).
- Writing/zoom smoothness at 3–6× after the tiled cache (P28); "Chế độ mượt" on a weak phone.
- Two-finger pan/zoom in every tool, silent 2-finger undo, dock no longer collapsing while writing (P29).
- PDF import speed on big files and from Google Drive (P30).
- Widgets resizing to full size on the user's launcher (HyperOS/Xiaomi), tapping an empty widget opens its config (P34).
- Vietnamese handwriting recognition accuracy (P31). Google Calendar account picker with 2+ accounts (P33).

### Open items
See `docs/INBOX.md`.

## 3. The user (likes, dislikes, how they work)
- Vietnamese speaker. Calls things "xấu / đẹp" on sight: show pictures. Logo: the backpack is out; round 1 (flat geometry) was called ugly except the N cut from a square ("Khối").
- Hates low-effort decoration (ruled lines behind screens), counts under folders, anything that repeats a word on screen, streaks. Later wish, not now: a study tab with pomodoro and something that grows.
- Vietnamese speaker. Wants short answers, tables for comparisons, light tasks done immediately, questions only when
  truly blocked (with a default). If there is a clearly better way, do it and say why in one sentence.
- Does NOT build locally, has no Android Studio. Everything builds on GitHub Actions. Never ask them to run Gradle.
- Runs work by typing `chạy` (or `chạy P38`) in a new Claude Code cloud session with the model/effort the manager names. At most 2 sessions in parallel (HTTP 429 otherwise).
- Cost-aware: dislikes Opus/high everywhere, also dislikes quality drops from cheap models. Mix per phase, each with a reason.
- Taste: Apple-Music-like "expensive", clean, creative UI; smooth animation; no AI-looking UI (no gradients outside
  DESIGN.md, no emoji, no ALL-CAPS labels, no hint text); warm short UI sounds (set A). Logo: "Khối" (N cut from a square, `docs/spec/brand-and-sound.md`). Design canvas: https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy (compare screenshots with it).
- Loves and must KEEP: low ink latency and the writing feel, smart pen offset, nice-looking handwriting, 2/3-finger
  undo/redo, Lịch tab, quick capture, handwriting search, in-app update, sounds, widgets.
- Real usage: subject folders (Toán, Hoá, Lý, Sinh, Sử, Văn) full of formula pages, PDFs and quick notes.
- Keystore: lazy about it. Dev key is committed on purpose. Remind only before Google Play publishing; never change it.

## 4. Hard lessons (do not repeat)
1. **Never change the pen input/wet-ink path** (InProgressStrokesView, brush, predictor, offset input) without an
   explicit user request and an A/B switch. (P38 has that request for the offset matrix only.) P18 "invisible smoothing" ruined the writing feel and broke the offset hook;
   P19b reverted it. Dry-ink rendering may change only if it looks identical (P28 keeps the old path behind
   `RenderCache.TILED`).
2. Executors must push straight to `main` (`git push origin HEAD:main`), never `claude/*` branches, or the next session
   cannot see the work.
3. HTTP 429 in cloud sessions = proxy rate limit. Fixes in place: `tools/claude-setup.sh` prefetches the SDK and all
   dependencies; build with `./gradlew --offline` first; retries/backoff in gradle.properties; max 2 parallel sessions.
   The user's Claude Code environment "Setup script" must be this one line (the script runs outside the repo dir):
   `f=$(find / -path '*/tools/claude-setup.sh' -not -path '/proc/*' 2>/dev/null | head -1); [ -n "$f" ] && bash "$f"; true`
4. Reports from other AIs were accurate when spot-checked, but executors still verify each claim in code before fixing.
5. In the manager sandbox Maven is blocked (403): the manager cannot build. Use the look loop (CLAUDE.md): it compiles, tests and returns
   screenshots through a branch; several workers can each use `look-<name>`. A faithful drawing found what mock-ups hid: two widgets had lost columns for weeks. Git fetch needs an explicit refspec here:
   `git fetch -q origin main:refs/remotes/origin/main && git reset --hard origin/main`.
6. Every `[deploy]` commit rewrites `release/notes.md` (≤ 5 short Vietnamese lines, user-visible changes only).

## 5. How to continue (manager loop)
1. Ask the user how the latest build feels, starting with the "not confirmed" list above. Fix 1–2-file bugs yourself
   (push, watch CI). Put bigger items in `docs/INBOX.md`, then write phase files `docs/phases/P36-*.md` using the
   template below. When the user is back with a USB cable: install the APK with adb and check on the phone (screenshots, `dumpsys gfxinfo`).
2. Plan table for the user: phase · nội dung · model · effort · song song? · deploy, one reason per row. Parallel phases
   get adjacent numbers and non-overlapping `Touches`.
3. Models: Opus 5.6 medium for feel, taste and architecture; Opus 5.6 low for specified features across modules; Sonnet 5.6 medium
   for small clear work. High only after a failed attempt or for data-loss risk.
4. Tell the user: open N sessions, pick the named model/effort, type `chạy`.
5. When the chat grows long, update this file (state, decisions, lessons, next steps).

Phase template: `docs/PHASE.template.md`. Check a plan with `python3 tools/phase.py lint`, archive finished ones with `archive`.

## 6. Map of docs
- `CLAUDE.md` build/CI rules, stack, code map, hard rules. `docs/DESIGN.md` locked look and motion (v3 changes on top).
- `docs/spec/` topic specs; `v3/` and `v4/` overhaul specs; `legacy-behaviour.md` old-app behaviour (two walkthroughs);
  `notes.md` research findings; `brand-and-sound.md` logo/sound picks.
- `docs/phases/P*.md` open phases (spec + status + log); `archive/` finished ones. `docs/INBOX.md` user bugs/wishes.
- `docs/EXECUTOR.md` what a session does when the user types `chạy`; `scripts/check.sh` = logic tests, CI = everything.
- `assets-src/` logo and sound sources; `assets/CREDITS.md` third-party assets (Kenney CC0).

## 7. Fixed decisions (still valid)
No Rust/NDK (Ink has a native core). Calendar via CalendarContract (no OAuth, no API keys). App id `vn.noteri.android`
(installs beside the old app; data moves via old .noteri backup → "Nhập từ bản cũ"). Network only for the update check
and the one-time ML Kit model download after consent. Blur only on floating chrome. PDF: PdfRenderer default,
androidx.pdf fallback with timeout. The dock never collapses; the Cursor button is its handle. HoldToShape is a setting, default off.
4-finger tap default none. Widgets: SizeMode.Exact, no maxResize.
