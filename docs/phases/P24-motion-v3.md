Status: CLAIMED 2026-12-02T14:35Z
Needs: P23
Touches: app/src/main/java/vn/noteri/feature/intro/**, app/src/main/java/vn/noteri/nav/**, app/src/main/java/vn/noteri/feature/library/DocTransition.kt, app/src/main/java/vn/noteri/feature/editor/EditorScreen.kt, app/src/main/java/vn/noteri/feature/editor/canvas/SurfaceSnapshot.kt, app/src/main/java/vn/noteri/feature/calendar/CalendarTransitions.kt, app/src/main/java/vn/noteri/MainActivity.kt, app/src/main/res/values*/themes.xml, app/src/test/**, release/**
Model: Opus 5.5 · medium — motion feel and the SurfaceView/transition interplay need judgment and device-level care
Chain: no
Deploy: yes · Screenshots: ≤6
Read: docs/spec/v3/motion.md (all), preview artboard IntroV3

## Do
New intro with seamless system-splash handoff; unified back (arrow = system back); surface snapshot during transitions;
container transform thumbnail ↔ page with predictive back; folder open tint expansion; tab and calendar zoom transitions;
sound timing. Record a frame-time check with the debug overlay for open/close (no frame > 16ms on the test device class).
Update release/notes.md.
## Done when
- [ ] Robolectric screenshots of intro key frames; transition progress screenshots at 0/35/70/100% for open and predictive back.
- [ ] Test: top-bar back and system back invoke the same callback.
## Log
