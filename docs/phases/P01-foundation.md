Status: DONE
Needs: -
Touches: settings.gradle.kts, build.gradle.kts, gradle/**, app/build.gradle.kts, app/proguard-rules.pro, app/src/main/AndroidManifest.xml, app/src/main/res/**, app/src/main/java/vn/noteri/{App,MainActivity,AppContainer}.kt, app/src/main/java/vn/noteri/nav/**, app/src/main/java/vn/noteri/core/design/**, app/src/test/**, .github/workflows/**, tools/**
Model: Sonnet 5.5 · medium — build setup + shell from a precise spec; failures are mechanical and CI shows them
Chain: ok
Deploy: no (P02 deploys, so the first installed build already has the updater) · Screenshots: ≤4
Read: CLAUDE.md, docs/DESIGN.md, docs/spec/architecture.md, docs/spec/notes.md, preview artboard Main

## Do
1. Gradle (Kotlin DSL, `gradle/libs.versions.toml`): AGP 9.2.x built-in Kotlin + compose compiler plugin + KSP,
   compileSdk/targetSdk 37, minSdk 28, JVM 17. applicationId `vn.noteri.android`, label "Noteri", versionCode from env
   NOTERI_VERSION_CODE (default 1), versionName "2.0.<code>". Release: R8 full, shrinkResources; debug AND release signed
   with `ci/noteri-dev.keystore` (passwords `noteri-dev`, alias `noteri`). Wrapper is in the repo (Gradle 9.4.1).
2. Deps: Compose BOM, material3, activity-compose, navigation (type-safe; Navigation 3 if stable), lifecycle-viewmodel-compose,
   kotlinx-serialization, kotlinx-collections-immutable, core-splashscreen, datastore-preferences. Tests: junit, Robolectric
   (`@Config(sdk=[36])` if 37 unsupported), Roborazzi (+compose), compose ui-test.
3. Design: keep the pre-written tokens in core/design (v2). Add `Modifier.material(shape)` (RenderEffect blur 28dp
   behind floating chrome on API 31+ via a graphicsLayer/`Modifier.blur` on a captured backdrop or the Haze-style
   approach; if a real backdrop blur is not achievable cheaply in Compose, use colors.material over content with a
   1px materialBorder and document it), `Icons.kt` (gear, search, plus, back, chevron, more, library, calendar, pen,
   highlighter, eraser, lasso, text, image, mic, check, bell), `LargeTitleScaffold` (large title that collapses into a
   centred 17sp title + hairline when scrolled; gear slot top-right). Bundle Google Sans Flex variable TTF from
   github.com/google/fonts; verify Vietnamese glyphs in a screenshot ("Ả ữ ệ ỗ Đ"), else Be Vietnam Pro.
4. Shell: MainActivity edge-to-edge, highest refresh-rate mode, splash in bg colour, predictive back. Home =
   HorizontalPager(Thư viện, Hôm nay) with placeholder pages using LargeTitleScaffold; floating tab bar (2 tabs, capsule
   highlight follows pager position+offset continuously) bottom-left; floating round "+" bottom-right; both material.
   Route stubs: Editor, Settings, Search, Calibrate, Onboarding.
5. Launcher icon: adaptive vector (a page with two ink lines on the accent colour, monochrome layer for themed icons).
6. Roborazzi: Home light/dark at 360x800dp and 412x915dp, plus font scale 1.3.
7. CI (.github/workflows/android.yml exists): match task names; get main green. Fix tools/setup-android.sh URL if needed.
## Done when
- [x] CI green; artifact `screenshots` shows Home close to preview artboard Main (light + dark).
- [x] Tab capsule tracks the swipe continuously; tapping a tab animates the pager (Motion.emphasized).
- [x] grep: no hex colours / raw dp / durations outside core/design (tests excluded).
## Log

- Gradle: AGP 9.2.1, Kotlin 2.4.21, KSP 2.3.14, BOM 2026.11.01, nav-compose 2.10.2 (type-safe), Roborazzi 1.80.0, Robolectric 4.18.1 (sdk 36).
- compileSdk must be 37.1 (Compose 1.13 needs it): `release(37) { minorApiLevel = 1 }`; setup-android.sh now installs platforms;android-37.1.
- Font: google_sans_flex.ttf (variable, from jsDelivr google/fonts; github.com is blocked in sandbox). Vietnamese glyphs verified in screenshots.
- Material(): no real backdrop blur (documented in Material.kt): translucent tint + hairline border, shadow in light only.
- Home pager/tab bar live in nav/home/ (Touches only allowed nav/**); P03/P05 replace the placeholders.
- Tests: TabMathTest, DesignRulesTest (greps hex/raw dp/tween), HomeScreenshotTest (5 shots in app/build/outputs/roborazzi).