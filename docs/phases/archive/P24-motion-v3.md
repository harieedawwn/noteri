Status: DONE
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
- [x] Robolectric screenshots of intro key frames; transition progress screenshots at 0/35/70/100% for open and predictive back.
- [x] Test: top-bar back and system back invoke the same callback.
## Log
- 2026-12-02: Intro rewritten (IntroTimeline/IntroDraw/IntroScreen): splash bg = icon_bg blue + 240dp icon, frame 0 maps the
  adaptive foreground exactly (logo centre 256,254); hop/squash, paper tucks then slides out, white wordmark, gold line,
  blue clip contracts to the 160dp tile, tile fades/scales to 0.86 (1680ms). Time read only in draw/graphicsLayer.
  MainActivity scales/fades the app 0.96→1 behind via a MutableFloatState; enableEdgeToEdge() before setContent so
  centres match. Reduced motion = 250ms fade of frame 0. Tap jumps to the contraction.
- Back: nav/SystemBack.kt `rememberSystemBack()` (dispatcher.onBackPressed) for editor, folder, search, settings arrows;
  ui_close plays from `CloseSoundOnPop` when an editor/folder entry leaves the back stack (commit only). Editor saves
  (with thumbnail) when its exit transition starts, so arrow and gesture share the save too.
- DocTransition: spring 0.9/380, scaleToBounds(Crop) (no ink-view relayout per frame), overlay clip radius 12→0 tied
  to the transition, fades centred at 35%. Predictive back seeks the same transform (no separate 0.9-scale stage).
- SurfaceSnapshot: wet InProgressStrokesView hidden while the route moves; on close the viewport is recorded via
  Picture (sync, first frame ready) instead of PixelCopy and drawn in place of the faded live view.
- Home pager: shared-axis fade/parallax per page; ui_page on settle only (removed the tap sound in FloatingTabBar).
- Not done: folder flap-tint expansion (needs FolderPocket/FolderScreen outside Touches) and the device frame-time
  check (no device here). Calendar view zoom already existed from P19 (centred on the pinched day).
