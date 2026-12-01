Status: TODO
Needs: P10
Touches: app/src/main/res/{drawable,mipmap-anydpi-v26,raw,values}/**, app/src/main/java/vn/noteri/core/sound/**, app/src/main/java/vn/noteri/feature/intro/**, app/src/main/java/vn/noteri/MainActivity.kt, app/src/main/java/vn/noteri/feature/settings/**, app/src/test/**, assets/**
Model: Sonnet 5.5 · medium — logo paths, timeline and sound slots are fully specified; the user already picked them
Chain: no
Deploy: yes (the user must hear the sounds and see the intro on the phone) · Screenshots: ≤4
Read: docs/spec/brand-and-sound.md (all), assets-src/logo/, assets-src/sounds/, preview canvas page "Logo và âm thanh"

## Do
1. Use the picks recorded in docs/spec/brand-and-sound.md (if still PENDING, use the defaults and say so in the report).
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
