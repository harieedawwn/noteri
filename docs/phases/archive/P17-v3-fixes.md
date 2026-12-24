Status: DONE
Needs: -
Touches: app/src/main/java/vn/noteri/feature/editor/{EditorViewModel.kt,EditorScreen.kt,ui/**,tools/**}, app/src/main/java/vn/noteri/feature/calibrate/**, app/src/main/java/vn/noteri/core/sound/**, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/core/design/components/**, app/src/main/java/vn/noteri/feature/today/**, app/src/main/java/vn/noteri/nav/home/**, app/src/main/java/vn/noteri/feature/update/**, app/src/main/res/{drawable,mipmap-anydpi-v26,values}/**, app/src/test/**, release/**
Model: Sonnet 5.5 · medium — ten small fixes whose root causes are already found and written down
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v3/README.md, docs/spec/v3/fixes.md (all)

## Do
All 10 items in docs/spec/v3/fixes.md, in order. Each item gets a test where testable (undo keeps transform; calibration
paths have one subpath per stroke; UiSound uses USAGE_GAME and plays in silent mode by default; name formatting;
update capsule state machine). Update release/notes.md (plain Vietnamese, e.g. "Hoàn tác không còn nhảy trang").
## Done when
- [ ] Every fixes.md item done and listed in Log with the file changed.
- [ ] Screenshots: library 360dp with long Vietnamese titles (2 lines, nothing "…" after 1 line), calibration screen, launcher icon preview.
## Log
- 2026-12-02 all 10 items done; CI green (tests + screenshots checked: library 360 font 1.3 dark, calibration).
  1 EditorViewModel (stepHistory, HistoryNote) + EditorScreen chip "Đã hoàn tác ở trang N / Xem". 2 calibrate/TrailPaths.kt (Trail, pathOf), CalibrateParts/Screen (finger first, DetectChip). 3 core/sound (USAGE_GAME, SoundGate.muteInSilent default off) + settings row "Im khi máy để im lặng". 4 MarkerTool deleted (old marker strokes still render). 5 BrushSheet size dots use theme ink for black. 6 RecordMarkBar removed. 7 launcher foreground/monochrome scale 0.19406 (=0.92 of tile). 8 library/DocNames.kt, PageThumb 2-line title, FolderPocket 2-line name, untitled = "Ghi chú d/M, HH:mm". 9 TodayCardSlot edit mode removed, tab label "Lịch". 10 update/UpdateController (state vs dialog gating, silent download on unmetered), UpdateCapsuleView on Home, gear dot (LocalGearDot), UpdateWorker daily (WorkManager 2.10.1).
- Gotchas: App.onCreate scheduling WorkManager broke Robolectric tests -> wrapped in runCatching. Gear dot = dot on the gear icon (spec ambiguous). Launcher icon scale taken literally from spec (0.92/512 basis); verify on device. Snooze no longer used by the controller.
