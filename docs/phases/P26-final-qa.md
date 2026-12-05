Status: DONE
Needs: P21, P22, P25
Touches: anything, small diffs only
Model: Opus 5.5 · medium — whole-app taste, parity and performance review; judgment over volume
Chain: no
Deploy: yes · Screenshots: ≤10
Read: docs/spec/v3/README.md, docs/spec/legacy-behaviour.md, all P17–P25 Logs, the preview canvas page v3

## Do
1. Walk every screen (light/dim/dark, 360dp, font 1.3, long Vietnamese) against the v3 artboards; fix defects.
2. Re-run the legacy parity check end to end (legacy-web in a headless browser if available) and close gaps.
3. Performance: compose reports, editor frame times, startup; add a Baseline Profile job to CI if an emulator run fits in ~15 min.
4. Update HANDOFF.md; remind the user that a real keystore is only needed for Google Play.
## Done when
- [ ] Every Done-when of P17–P25 re-checked. Report ends with a 10-line device test checklist.
## Log
- 2026-12-02 (part 1, user requests): closing a page by back gesture no longer re-sorts the library under the moving
  page: the PostExit save is now `save(quiet = true)` (ink files only); the library row + thumbnail update in onCleared,
  after the transition. ProgressCornerShape returns Outline.Rounded (no Path per frame). New "Tạo mới" sheet
  (CreateSheet.kt + CreateArt.kt, tokens in core/design/CreateDims.kt): hero tiles Trang mới / Ghi âm, 2×2 grid, per-kind
  tint, canvas art (audio bars + page wave animate in draw phase only), staggered rise-in (Motion.STAGGER_MS).
  New-folder sheet with live pocket preview, colour and icon (NewFolderSheet.kt; repo.createFolder takes icon).
  Tests: P26ScreenshotTest (create/new-folder, light/dark, font 1.3). Gotcha: P15 photoEditor and Calendar screenshot
  tests are flaky on a loaded container (timing / CME), they pass alone.
- Remaining (exact): Do 1 (walk every screen vs v3 artboards), Do 2 (legacy parity re-run), Do 3 (perf + Baseline
  Profile job), Do 4 (HANDOFF.md), INBOX item "folder lid colour → folder header", the 10-line device checklist.
- 2026-12-02 (part 1b, user message mid-session): update check now pops the dialog as soon as a newer build is found
  (launch + ON_RESUME, throttled by CHECK_EVERY_MS 6h; "Để sau" mutes that version for the process; launch+resume
  share one fetch). Calendar query filters `visible = 1` and Google holiday calendars (ownerAccount LIKE
  '%#holiday@group.v.calendar.google.com'), falling back to no filter if the provider rejects it. Palm rejection
  defaults off until a stylus is first seen (explicit user choice wins). Week widget: columns used fillMaxSize →
  only Monday rendered; now defaultWeight + fillMaxHeight, with month title + "Tuần n". Countdown/page/sticky/folder
  widgets drop `configuration_optional`. Rest of the widget wishes → P27.
- 2026-12-02 (part 1c, user: swipe home from a page lags): Ink's wet layer (front-buffered SurfaceView) now also
  hides while the window has no focus or the editor is not RESUMED (SurfaceSnapshot.kt: focus listener + lifecycle
  observer), so the system home/recents animation scales a plain window. ON_PAUSE writes ink only; the thumbnail is
  drawn at ON_STOP (after the system animation) via a `thumbStale` flag; a no-change thumbnail save returns early.
  Folder colour/icon pickers: unpicked icons on surface2, picked = folder colour + ring with gap + spring pop, colour
  dot shows a check, "none" is a diagonal stroke (Pickers.kt PickChip). Gotcha: the user's reference photo did not
  come with the message; the create sheet was kept as in part 1.
- 2026-12-02 (part 1d, user): 14 more folder icons; "Màu khác" chip opens 30 custom swatches (10 hues × 3 tones)
  stored as opaque ARGB in Folder.colorIndex (negative); FolderColors.of(code) resolves preset index or custom (back =
  25% darker). Gotcha: P15ImageDocTest photoEditor fails in this container even on untouched main; CI passes it.
  Fixed CI flake: AlarmManagerScheduler.rescheduleAll ran twice at once on IO (CME on `planned`); now under a Mutex.
- 2026-12-05 (manager): closed. Remaining review moved to P35, perf to P28, week widget v2 to P34 (QA report, docs/spec/v4).
