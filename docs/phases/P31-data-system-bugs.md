Status: DONE
Needs: P27
Touches: app/src/main/java/vn/noteri/feature/update/**, feature/backup/**, feature/export/**, feature/library/LibraryOverlays.kt, feature/library/DragReorder.kt, feature/search/**, capture files (QuickCaptureActivity, CaptureSession, CaptureScreen), feature/audio/**, feature/settings/ThemeComponents.kt, feature/recognize/**, feature/settings/WritePage.kt, feature/calibrate/**, AppContainer.kt (backup list only), app/src/test/**
Model: Sonnet 5.5 · high — many separate bugs in existing code, each needs reproduction by a test first
Chain: no
Deploy: yes · Screenshots: ≤3
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §II.3–7, §II.9, §II.11–14, §II.17

## Do
Work in this order (data loss first). For each item: a failing test where practical, then the fix.
1. Backup and export: folder export works (§II.4); export MIME follows the chosen format, "wt" mode, sheet can't be
   dismissed while busy (§II.5); "replace all" restore also clears timetable, page_text, thumbs, pdf cache; backups
   include timetable and all settings; legacy import unzips once and keeps landscape PDF page sizes (§II.9).
2. QuickCapture: one Mutex around save, one doc and one "Ghi nhanh" folder ever; undo button enabled from state (§II.6).
3. Recorder: saving survives closing the sheet (app scope); closing the create overlay while holding to record stops
   the recorder; player prepare and metadata off main (§II.7).
4. Update: ApkInstaller copy off main; background check honours snooze and shows no dialog; verify by SHA-256 or bytes;
   failed download shows a short error; replace the target file safely (§II.3).
5. Library: unregister pockets that leave the screen; long-press works on new items (rememberUpdatedState); long-press
   menus in Search (§II.11).
6. Hue/strength sliders keep each other's values (§II.12).
7. Handwriting recognition: retry row retries; diacritics stay on their line (group by baseline band, attach small marks
   to the nearest line); coordinates relative to the line box (§II.13). Test with Vietnamese samples.
8. Calibration: points survive scrolling (session in board coordinates, not screen); switching tabs shows the latest
   saved values (§II.14).
9. Tests that split paths on "/" use File/Path APIs so they pass on Windows too (§II.17). P15ImageDocTest passes on CI;
   if it only fails on Windows, note it and move on.

## Done when
- [ ] Every item has a test or a one-line reason why not, and CI is green.
- [ ] If the session runs long, stop after item 4 as PARTIAL with the exact remaining items.

## Log
- 2026-12-05 (executor): all 9 items done in code, tests in `P31DataTest` (Robolectric: backup/restore/export contract/settings/legacy) and `P31LogicTest` (pure JVM).
  1. Folder export: SAF launcher hoisted to `LibraryOverlays` (menu rows unmount on close). Export sheet: `ExportFiles.createContract { mime }` reads the MIME at launch, "wt" mode, sheet can't be dismissed while busy. Replace restore now also clears `timetable`, `page_text`, `thumbs/`, `cacheDir/pdf/`; backup writes `timetable` (new `TodayData.timetable`, old backups still load) and all user settings (`SettingsBackup.kt`: `backupMap`/`restoreMap`; old 2-key backups still load). Legacy import: preview uses `LegacyReader.read(skipBlobs = true)` (blobs unpacked once) and every PDF page keeps its own size (`pdfPageSizes`).
  2. `CaptureSession.saveNow` under a `Mutex`; `CaptureStore.folderId` under a process-wide `Mutex`; undo/redo read a Compose state version.
  3. Recorder: save/import run on `container.appScope`; closing Create mid-hold cancels the recorder (`handedOff` flag in `rememberHoldRecord`); `AudioPlayer.loadAsync` (prepare on IO, generation guard) used by the sheets, `PlayerSheet` reads metadata off main. The sync `load` stays for `EditorViewModel` (outside Touches).
  4. Update: install runs on IO; background (worker) check never opens the dialog and skips auto-download for a snoozed version; "Để sau" persists the 24 h snooze; signer check by SHA-256 (`ApkVerifier.sameSigners`); `Files.move(REPLACE_EXISTING)`; `downloadFailed` flag shows `update_download_failed` in the dialog.
  5. `dropTarget` unregisters its pocket on dispose; `dragReorder` uses `rememberUpdatedState` for all callbacks; Search: long-press on docs (`DocCell(onLongPress)`) and folders opens the menu.
  6. `TrackSlider` uses `rememberUpdatedState` for `onChange`/`onDone`.
  7. `LineGrouper`: small strokes (< 0.6 × median of the taller half) join the nearest line instead of forming their own; `MlKitRecognizer` sends points relative to the line box; the failed-model row retries (`retryRecognize`) instead of switching recognition off.
  8. `CalibrationSession` works in board coordinates (`fit(ox, oy)` converts); switching tabs flushes and shows the latest saved values per tab.
  9. `DesignRulesTest` uses `invariantSeparatorsPath`; `PdfRepository.displayName` also cuts at `\`. `P15ImageDocTest` untouched (passes on CI, Windows-only failure per the report).
- No test for items 5 (DragState pocket map is private and needs a LazyStaggeredGridState) and 6 (pointer gestures in a Compose slider): reasoned from the code, both fixes are one-line `rememberUpdatedState` / `DisposableEffect` changes.
