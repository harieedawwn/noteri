# HANDOFF — read this first (state 2026-12-24)

If you are a new chat and the user only sent the repo link: you are the **manager** for this project. Read this file,
then `CLAUDE.md`, then `docs/INBOX.md`. Do not re-plan finished work. Talk to the user in Vietnamese, short, tables
for comparisons; write files for AIs in English. If a phase prompt brought you here instead, you are an **executor**:
follow `docs/EXECUTOR_PROMPT.md` and the phase file, nothing else.

## 1. What this is
Noteri: a handwriting notebook app for Android phones/tablets (Kotlin + Jetpack Compose), a native rewrite of the user's
old web/Capacitor app (`legacy-web/`, reference only). Features: notebooks with ink, PDF annotation, sticky notes, text,
images, mind maps, audio recorder, smart highlighter, pen offset calibration, Lịch tab (Google Calendar through the
device calendar, to-dos, important days, timetable), quick capture, handwriting search (ML Kit), 10 Glance widgets,
in-app update, UI sounds, animated logo intro, themes (Sáng/Dịu/Tối/Theo máy + 12 palettes + pure hue).

## 2. State
- Phases P01–P35 are all DONE. CI on `main` is green. Latest APK is published at the fixed link (see CLAUDE.md).
- History: P01–P16 first build; P17–P27 "v3" overhaul from 16 user requests (`docs/spec/v3/`); P28–P35 "v4" fixes from
  a QA report by another AI (`docs/spec/v4/README.md` + `qa-report.md`; per-item status in the P35 Log).
- No phase is TODO. Next work = the user's feedback on the latest build + `docs/INBOX.md` → manager plans P36+.

### Not yet confirmed on a real device (ask the user about these first)
- Writing/zoom smoothness at 3–6× after the tiled cache (P28); "Chế độ mượt" on a weak phone.
- Two-finger pan/zoom in every tool, silent 2-finger undo, dock no longer collapsing while writing (P29).
- PDF import speed on big files and from Google Drive (P30).
- Widgets resizing to full size on the user's launcher (HyperOS/Xiaomi), tapping an empty widget opens its config (P34).
- Vietnamese handwriting recognition accuracy (P31). Google Calendar account picker with 2+ accounts (P33).

### Open items (also in docs/INBOX.md)
- `P31DataTest.settingsBackupRoundTripsEverythingTheUserChanged` is @Ignore (hangs under Robolectric): settings backup
  has no passing test.
- Opening a folder: the pocket lid colour should flow into the folder screen header (FolderPocket/FolderScreen).
- Optional ideas never requested firmly: search text inside PDFs + highlighter snapping to PDF text lines; partial-stroke
  eraser via androidx.ink 1.1 when stable; MIDI→WAV (dropped).
- Baseline profile: skipped (no emulator job in CI).

## 3. The user (likes, dislikes, how they work)
- Vietnamese speaker. Wants short answers, tables for comparisons, light tasks done immediately, questions only when
  truly blocked (with a default). If there is a clearly better way, do it and say why in one sentence.
- Does NOT build locally, has no Android Studio. Everything builds on GitHub Actions. Never ask them to run Gradle.
- Runs work by pasting ONE reusable prompt (`docs/EXECUTOR_PROMPT.md`) into Claude Code cloud sessions, adding
  "Làm P##" and picking the model/effort the manager names. At most 2 sessions in parallel (HTTP 429 otherwise).
- Cost-aware: dislikes Opus/high everywhere, also dislikes quality drops from cheap models. Mix per phase, each with a reason.
- Taste: Apple-Music-like "expensive", clean, creative UI; smooth animation; no AI-looking UI (no gradients outside
  DESIGN.md, no emoji, no ALL-CAPS labels, no hint text); warm short UI sounds (set A). Logo C (backpack, plain lightly
  ruled paper). Design canvas: https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy (compare screenshots with it).
- Loves and must KEEP: low ink latency and the writing feel, smart pen offset, nice-looking handwriting, 2/3-finger
  undo/redo, Lịch tab, quick capture, handwriting search, in-app update, sounds, widgets.
- Real usage: subject folders (Toán, Hoá, Lý, Sinh, Sử, Văn) full of formula pages, PDFs and quick notes.
- Keystore: lazy about it. Dev key is committed on purpose. Remind only before Google Play publishing; never change it.

## 4. Hard lessons (do not repeat)
1. **Never change the pen input/wet-ink path** (InProgressStrokesView, brush, predictor, offset input) without an
   explicit user request and an A/B switch. P18 "invisible smoothing" ruined the writing feel and broke the offset hook;
   P19b reverted it. Dry-ink rendering may change only if it looks identical (P28 keeps the old path behind
   `RenderCache.TILED`).
2. Executors must push straight to `main` (`git push origin HEAD:main`), never `claude/*` branches, or the next session
   cannot see the work.
3. HTTP 429 in cloud sessions = proxy rate limit. Fixes in place: `tools/claude-setup.sh` prefetches the SDK and all
   dependencies; build with `./gradlew --offline` first; retries/backoff in gradle.properties; max 2 parallel sessions.
   The user's Claude Code environment "Setup script" must be this one line (the script runs outside the repo dir):
   `f=$(find / -path '*/tools/claude-setup.sh' -not -path '/proc/*' 2>/dev/null | head -1); [ -n "$f" ] && bash "$f"; true`
4. Reports from other AIs were accurate when spot-checked, but executors still verify each claim in code before fixing.
5. In the manager sandbox Maven is blocked (403): the manager cannot build. Small fixes are pushed and checked with
   `gh run watch <id> --interval 60`. Git fetch needs an explicit refspec here:
   `git fetch -q origin main:refs/remotes/origin/main && git reset --hard origin/main`.
6. Every `[deploy]` commit rewrites `release/notes.md` (≤ 5 short Vietnamese lines, user-visible changes only).

## 5. How to continue (manager loop)
1. Ask the user how the latest build feels, starting with the "not confirmed" list above. Fix 1–2-file bugs yourself
   (push, watch CI). Put bigger items in `docs/INBOX.md`, then write phase files `docs/phases/P36-*.md` using the
   template below.
2. Plan table for the user: phase · nội dung · model · effort · song song? · deploy, one reason per row. Parallel phases
   get adjacent numbers and non-overlapping `Touches`.
3. Model guide: Opus 5.5 medium for taste/ambiguity/architecture (high only for risky rendering/perf); Sonnet 5.5
   high for debugging existing code; Sonnet medium for clear specs; low for mechanical edits.
4. Tell the user: open N sessions, paste `docs/EXECUTOR_PROMPT.md` + "Làm P##", pick the named model/effort.
5. When the chat grows long, update this file (state, decisions, lessons, next steps).

Phase file template:
```
Status: TODO            # TODO | CLAIMED <UTC> | PARTIAL | DONE
Needs: P35
Touches: app/src/main/java/vn/noteri/feature/x/**
Model: Sonnet 5.5 · high — <reason>
Chain: ok | no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/...
## Do
## Done when
- [ ] checkable result
## Log
```

## 6. Map of docs
- `CLAUDE.md` build/CI rules, stack, code map, hard rules. `docs/DESIGN.md` locked look and motion (v3 changes on top).
- `docs/spec/` topic specs; `v3/` and `v4/` overhaul specs; `legacy-behaviour.md` old-app behaviour (two walkthroughs);
  `notes.md` research findings; `brand-and-sound.md` logo/sound picks.
- `docs/phases/P*.md` one file per phase (spec + status + log). `docs/INBOX.md` user bugs/wishes.
- `docs/EXECUTOR_PROMPT.md` the prompt the user pastes into Claude Code.
- `assets-src/` logo and sound sources; `assets/CREDITS.md` third-party assets (Kenney CC0).

## 7. Fixed decisions (still valid)
No Rust/NDK (Ink has a native core). Calendar via CalendarContract (no OAuth, no API keys). App id `vn.noteri.android`
(installs beside the old app; data moves via old .noteri backup → "Nhập từ bản cũ"). Network only for the update check
and the one-time ML Kit model download after consent. Blur only on floating chrome. PDF: PdfRenderer default,
androidx.pdf fallback with timeout. Dock collapses only via the Cursor button. HoldToShape is a setting, default off.
4-finger tap default none. Widgets: SizeMode.Responsive, no maxResize.
