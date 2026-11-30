Status: TODO
Needs: -
Touches: settings.gradle.kts, build.gradle.kts, gradle/**, app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/res/**, app/src/main/java/vn/noteri/{App,MainActivity,AppContainer}.kt, app/src/main/java/vn/noteri/nav/**, app/src/main/java/vn/noteri/core/design/**, app/src/test/**, .github/workflows/**, tools/**
Model: Sonnet 5.5 · medium — build setup from a precise spec; failures are mechanical and CI shows them
Chain: no
Deploy: yes (first installable APK) · Screenshots: ≤3
Read: CLAUDE.md, docs/DESIGN.md, docs/spec/architecture.md, docs/spec/notes.md

## Do
1. Gradle project (Kotlin DSL, version catalog `gradle/libs.versions.toml`): AGP 9.2.x with built-in Kotlin, compose
   compiler plugin, KSP (for Room later), compileSdk 37, targetSdk 37, minSdk 28, Java/JVM 17 target, wrapper already
   in repo (gradle 9.4.1). applicationId `vn.noteri.android`, app name "Noteri", versionCode from env
   NOTERI_VERSION_CODE (default 1), versionName "2.0.<code>". Release: R8 full, shrinkResources, signingConfig from
   `ci/noteri-dev.keystore` (store/key password `noteri-dev`, alias `noteri`); debug uses the same key so debug
   and release builds update each other.
2. Dependencies (only what P01 uses + what later phases will need and is cheap to add now): Compose BOM, material3,
   activity-compose, navigation (type-safe; Navigation 3 if stable else navigation-compose), lifecycle-viewmodel-compose,
   kotlinx-serialization, kotlinx-collections-immutable, core-splashscreen. Test: junit, Robolectric, Roborazzi
   (compose + junit rule), compose ui-test. Robolectric may not support SDK 37 yet: pin `@Config(sdk = [36])` in tests.
3. Theme: use the pre-written `core/design/*` (do not redesign tokens). Bundle Google Sans Flex variable TTF from
   github.com/google/fonts (ofl/googlesansflex) into res/font, check it renders "Ả ữ ệ ỗ Đ" correctly in a screenshot;
   if Vietnamese glyphs are missing use Be Vietnam Pro (400/500/600/700) instead. Wire it into `NoteriTheme(family=…)`.
   Add `core/design/Icons.kt` with the icon set used by the preview (search, settings sliders, moon, plus, back, undo,
   redo, pen, marker, highlighter, eraser, lasso, text, image, mic, calendar, check, more) as ImageVectors, 24dp, 1.8 stroke.
4. Shell: `MainActivity` edge-to-edge, highest refresh-rate display mode, splash screen in bg colour with the app
   icon, predictive back on. `HomeScreen` = top bar (wordmark "noteri", search, settings) + tab labels "Thư viện" /
   "Hôm nay" with the hand-drawn underline that follows `pagerState.currentPage + currentPageOffsetFraction`
   (path from the preview: M2 6c14-4 30-5 46-3 8 1 16 2 24 0, stroke accent 3dp, width matches the active label) +
   `HorizontalPager(2)` with placeholder pages (empty state text for now) + FAB (64dp, Shapes.fab, accent).
   Routes stubbed for Editor, Calibrate, Settings.
5. Launcher icon: adaptive icon (foreground = a notebook cover in accent blue with a label strip, background bg colour,
   monochrome layer for themed icons). Draw it as a vector drawable.
6. Screenshot tests (Roborazzi): Home light + dark at 360x800dp and 412x915dp; font scale 1.3 variant.
7. CI: `.github/workflows/android.yml` exists; make the Gradle task names match (recordRoborazziDebug) and get it
   green. `tools/setup-android.sh`: fix the cmdline-tools URL if it 404s.

## Done when
- [ ] CI green on main; artifact `screenshots` contains the Home screenshots; they match the preview's look.
- [ ] `[deploy]` commit published Noteri.apk at https://github.com/harieedawwn/noteri/releases/download/app/Noteri.apk
- [ ] Swiping the pager moves the underline continuously; tapping a label animates the pager (Motion.emphasized).
- [ ] No hardcoded colours/dp/durations outside core/design (grep check).
- [ ] Report tells the user: install link, and that it installs next to the old NOTERI app (different app id).
## Log
