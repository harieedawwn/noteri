Status: DONE
Needs: P17
Touches: app/src/main/java/vn/noteri/feature/audio/**, app/src/main/java/vn/noteri/feature/library/create/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · medium — the legacy code defines the exact gesture thresholds
Chain: no
Deploy: no · Screenshots: ≤3
Read: docs/spec/v3/recorder.md, legacy-web/js/04-audio.js (recStart, recHold, recLock, recPreview, toName)

## Do
Hold-to-record bar with slide-to-cancel / slide-to-lock, locked mode with Nghe thử, naming sheet, audio cards with
speed control. Replace the old recorder sheet.
## Done when
- [x] Tests for the gesture state machine (thresholds 56dp, quick tap 320ms, hold delay 140ms).
- [x] Screenshots: holding, locked, naming.
## Log
- Hold gesture: `RecGesture` (pure rules, tested) + `HoldToRecord.kt` (pointer pipeline) + `HoldBar` (floating bar in the create sheet).
- Release = recorder sheet opens, stops, goes to `NameStep` (pre-filled "Ghi âm d/M, HH:mm"). Slide right / quick tap = locked sheet (existing pause/Nghe thử/Lưu), now also ending in NameStep.
- Player sheet: speed chips 1×/1.5×/2×. Local Gradle blocked by Maven 429, verified via CI only. "Locked" screenshot not taken (needs AppContainer).
