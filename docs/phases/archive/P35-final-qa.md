Status: DONE
Needs: P28, P29, P30, P31, P32, P33, P34
Touches: anything, small diffs only
Model: Opus 5.5 · medium — whole-app judgment; replaces P26's remaining review
Chain: no
Deploy: yes · Screenshots: ≤12
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md, Logs of P28–P34, P26 file (remaining Do 1–3)

## Do
1. Go through qa-report.md item by item: confirm fixed (test, screenshot or code line), or write it into docs/INBOX.md.
2. Walk every screen in portrait and landscape, Sáng and Tối, against the v3 artboards; fix small things directly.
3. Perf sanity: re-run P28's append/erase tests; no main-thread disk or PDF work (grep + StrictMode in debug).
4. Update HANDOFF.md; remind the user in the report that a real release key is only needed for Google Play.

## Done when
- [x] Every report item has a status line in this Log.

## Log
- 2026-12-05 (Opus 5.5) — report items, one status line each (verified by code grep + phase tests; screenshots from CI):
  - I.1 CreateSheet full height + theme tones: fixed P32 (NoteriSheet skipPartiallyExpanded, CreateTones; P32ScreenshotTest).
  - I.2 two-finger pan/zoom in every tool: fixed P29 (InputRouter POINTER_DOWN → GESTURE; P29InputTest).
  - I.3 copy-as-image removed: fixed P29 (no CopyAsImage/COPY_IMAGE left in code).
  - I.4 dock never collapses while writing: fixed P29 (no `drawing` in EditorUi; P29InputTest.writingNeverTouchesTheDockState).
  - I.5 landscape/compact UI: fixed P32 (Window.kt, compact tokens) + P28 (5.4) + P29 (5.2).
  - I.6 zoom lag: fixed P28 (512 px tiles, dirty-tile append, clip; P28RenderTest). Feel at 3–6× not tried on a device.
  - I.7 ShapeTool off the dock: fixed P29 (ToolRegistry `hidden`), hold-to-shape setting default off.
  - I.8 silent 2-finger undo + pointer-id bug: fixed P29 (GestureChip gone, MultiTapDetector by pointer id).
  - I.9 leaving a page: fixed P30 (NavGuards openOnce/popOwn, snapshot off main; P30LeaveSaveTest).
  - I.10 PDF import hang: fixed P30 (PdfRenderer first, androidx.pdf 4 s timeout, lazy page sizes).
  - I.11 widgets full-size + identity: fixed P34 (no maxResize*, Responsive). Real-launcher resize not tried.
  - I.12 Google Calendar accounts: fixed P33 (CalendarPrefs hidden set, AccountsSheet; P33CalendarTest).
  - I.13 permissions "Cho phép tất cả": fixed P33 (all-granted state, per-row request).
  - II.1 Settings crash API < 33: fixed by manager before P28.
  - II.2 ObjectRegistry thread safety: fixed P28 (PerThread scratch, lock-free mesh cache).
  - II.3 APK install ANR: fixed P31 (install on IO).
  - II.4 folder backup dead: fixed P31 (launcher hoisted to LibraryOverlays).
  - II.5 PNG/ZIP saved as .pdf: fixed P31 (createContract reads MIME at launch).
  - II.6 QuickCapture duplicates: fixed P31 (Mutex in CaptureSession/CaptureStore).
  - II.7 recorder loss/mic leak: fixed P31 (appScope save, cancel on close, loadAsync).
  - II.8 save/delete race: fixed P30 (SaveQueue, page clamp).
  - II.9 replace-restore leftovers: fixed P31 (clears timetable, page_text, thumbs, pdf cache).
  - II.10 eraser ignores pen offset: fixed P28 (SurfaceEraser applies tool offset).
  - II.11 drag reorder: fixed P31 (rememberUpdatedState, pocket unregister). No test (private state), reasoned from code.
  - II.12 hue/strength sliders reset: fixed P31 (TrackSlider rememberUpdatedState). No test.
  - II.13 Vietnamese recognition: fixed P31 (LineGrouper diacritic join, box-relative points, retry). Accuracy not tried on device.
  - II.14 calibration: fixed P31 (board coordinates, per-tab values).
  - II.15 editor small bugs: fixed P28/P29/P30 (ViewState, onDetached, fling, group duplicate, sticky back, camera target, strip).
  - II.16 reminders/settings: fixed P32/P33 (scaffold insets, update capsule, rescheduleAll, MY_PACKAGE_REPLACED).
  - II.17 failing unit tests: fixed P31 (path separators, displayName). P15ImageDocTest.photo* still fails locally only (Robolectric decode), green on CI.
  - Open, moved to INBOX: `P31DataTest.settingsBackupRoundTripsEverythingTheUserChanged` is @Ignore (hangs under Robolectric).
- Perf: no `runBlocking` left on main paths (only EditorViewModel.exportSource, which the export sheet calls on IO). Debug builds
  now set StrictMode (disk/network, penaltyLog) in App.onCreate.
- User picture fix (picture not received in session; best match "ugly when you type a lot"): sticky notes were fixed 150 pt wide and became a
  long narrow strip. `TextBox.fitted(pageW)` now widens a sticky (10 pt steps, up to 300 pt or the page edge, shifting left) until its text fits
  a square, then grows taller; never narrows a user-resized note. TextEditSheet field capped at 6 rows and scrolls inside, so the
  colour/size row stays visible. Test: P20MindTest.longStickyStaysPaperShaped.
