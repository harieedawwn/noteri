Status: CLAIMED 2026-12-05T13:31Z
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
