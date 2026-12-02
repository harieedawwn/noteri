# P24 motion v3 — artboard IntroV3

## Intro (user: "transition thứ nhất quá xấu và không mượt")
Seamless handoff: Android 12+ system splash = ink-blue (#2F4FD0) background + the bag icon (windowSplashScreenAnimatedIcon
= static foreground, same scale as IntroScreen's first frame), so there is no jump when Compose takes over.
Timeline: 0–120 hold · 120–640 bag hops (drop 26 → 0 with squash 0.92/1.06 → 1.05/0.95 → 1) · 260–820 paper slides up out
of the bag · 520–900 wordmark "noteri" fades up (white) · 700–1060 yellow underline grows, 2dp under the wordmark ·
1050–1570 the blue background CONTRACTS into the app-icon tile around the bag (clip rounded rect, emphasized spring)
while the Library scales 0.96→1 and fades in behind · 1380–1680 tile + bag fade/scale to 0.86. Tap skips to the end.
Cold start only; reduced motion = 250ms crossfade. Draw with Compose Canvas + PathParser paths (LogoPaths.kt), all
transforms in graphicsLayer, no recomposition per frame.

## Page open / close (user: arrow back and system back look different, one is buggy)
Root causes: (1) the editor page is an Ink `SurfaceView`/front-buffered surface; SurfaceViews do not scale/clip inside
Compose shared-bounds transforms, so the page pops or shows a black hole mid-animation; (2) the top-bar arrow calls
`nav.popBackStack()` (no predictive animation, different spec) while the system back gesture runs the predictive
seek — two different code paths.
Fix: (a) the top-bar back button dispatches `onBackPressedDispatcher.onBackPressed()` so both paths are identical;
(b) during any transition the live surface is replaced by a snapshot bitmap of the current viewport (PixelCopy of the
SurfaceView + Compose overlay), and the surface is re-shown only when the transition settles; (c) container transform
thumbnail ↔ page with shared bounds, corner radius 12 → 0, content crossfade at 35% progress, spring
(dampingRatio 0.9, stiffness 380); predictive back follows the finger (scale to 0.9, radius 28) then commits with the
reverse transform into the exact thumbnail; (d) folder open: the pocket's front flap colour expands into the folder screen
header tint; (e) Library ↔ Lịch tab: shared X-axis slide with the pager; (f) calendar view changes: zoom transition
centred on the pinched/selected day.

## Sounds on moments (set A)
Open = ui_open on transition start, close = ui_close at commit (not on predictive-back start), tab = ui_page when the
pager settles, sheets = ui_sheet. Nothing on scroll, typing, drawing.
