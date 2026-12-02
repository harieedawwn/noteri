Status: CLAIMED 2026-12-02T13:16Z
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
- [ ] Tests for the gesture state machine (thresholds 56dp, quick tap 320ms, hold delay 140ms).
- [ ] Screenshots: holding, locked, naming.
## Log
