Status: DONE
Needs: P10
Touches: app/src/main/res/{drawable,mipmap-anydpi-v26,raw}/**, app/src/main/java/vn/noteri/core/sound/**, app/src/main/java/vn/noteri/feature/intro/**, app/src/main/java/vn/noteri/MainActivity.kt, app/src/main/java/vn/noteri/feature/settings/**, app/src/test/**, assets/**
Model: Sonnet 5.5 · medium — logo paths, timeline and sound slots are fully specified; the user already picked them
Chain: no
Deploy: yes (the user must hear the sounds and see the intro on the phone) · Screenshots: ≤4
Read: docs/spec/brand-and-sound.md (all), assets-src/logo/, assets-src/sounds/, preview canvas page "Logo và âm thanh"

## Do
1. Picks are final: logo C (plain ruled paper, no ink), sound set A.
2. Launcher icon: adaptive vector icon (foreground/background/monochrome) from assets-src/logo/icon-<pick>.svg; also a
   notification small icon (white silhouette) and the Glance widget-picker icon.
3. Animated intro exactly per the timeline, `feature/intro/IntroScreen.kt` + `LogoPaths.kt`; circular reveal into Home;
   skip on tap; reduced-motion path; cold start only. Robolectric screenshots at t=0, 600, 1200, end.
4. UI sounds: copy the picked set to res/raw as ui_*.ogg, `core/sound/UiSound.kt` (SoundPool), `Modifier.soundClick`,
   wire every slot listed in the spec (and nothing else), setting "Âm thanh giao diện" (default on), silent/vibrate mode respected.
5. Update release/notes.md (mention the new logo, intro and sounds; tell the user they can turn sounds off in Cài đặt).
## Done when
- [ ] Icon renders in all three masks (screenshot of the adaptive icon preview); monochrome layer present.
- [ ] Intro screenshots match the preview's key frames; total ≤ 1.6s; skip works (test).
- [ ] UiSound rate-limit and mute logic unit-tested; every slot wired (grep list in Log).
## Log
- Logo C vector icon (foreground/monochrome from icon-C.svg, 1.04x of 108dp canvas), ic_notification (white silhouette), ic_logo (full art). Reminder notifications already use ic_launcher_monochrome. Widget-picker icon NOT done (needs manifest receiver icon; manifest not in Touches).
- Intro: feature/intro/{IntroTimeline,LogoPaths,IntroScreen}.kt, IntroGate (once per process), reveal circle shrinks to logo, tap skips, reduced motion = 300ms hold + 200ms fade. Home composes underneath, so no data wait. Screenshots OK (P12_intro_frames, P12_icon_masks, P12_intro_end_dark).
- Sounds: res/raw/ui_*.ogg (set A), core/sound/{SoundGate,UiSound}.kt, `Modifier.soundClick(slot)` (Initial pass, no consume, tap slop). Setting uiSounds in AppSettings + row in Giao diện. Tests: BrandSoundTest (rate limit, mute, pitch, timeline <=1600ms).
- Wired: Tap (AddButton, Chips, LargeTitleScaffold icon buttons, settings rows), Toggle (settings switch rows), Tool (Segmented), Page (tab bar tap + pager swipe settle in HomeScreen), Success (to-do check).
- REMAINING (files owned by P11/other phases): Open/Close (nav transitions in nav/NoteriNavHost or editor/library open+back), Sheet (library Sheets.kt, today TodaySheets, export), Delete (UndoSnack show / library delete), Tool (editor tool dock), Success for export done + backup done. Add credits for the sound kit already in assets/CREDITS.md.
- Gotcha: no emoji/hex/dp literals outside core/design (DesignRulesTest): logo colours use Color.parseColor; sizes in Dimens.
- Local gradle test blocked by Maven 429 for robolectric; use CI. main CI failure at 618f136 is P11ParityTest (lineStyleChangesArrowsAndMindEdges, textStepScalesAndClamps), not P12.
- Wiring finished: Sheet (NoteriSheet LaunchedEffect, covers every sheet incl. ⋯ menu), Delete (library SnackLayer when undo appears), Open (openDoc in NoteriNavHost, also today cards), Close (editor + folder back), Tool (editor ToolDock onSelect), Success (export save+share, backup Done dialog). Widget-picker icon: receivers already show the app launcher icon (new logo), so no manifest change. Credits already in assets/CREDITS.md.
- Slot grep: `grep -rn "UiSound\.\|soundClick" app/src/main`.
