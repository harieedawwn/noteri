Status: DONE
Needs: P09, P10, P11, P12, P13
Touches: anything, small diffs only
Model: Opus 5.5 · medium — taste and performance review of the whole app; judgment over volume
Chain: no
Deploy: yes · Screenshots: ≤8
Read: docs/DESIGN.md, docs/INBOX.md, all phase Logs, the preview

## Do
1. Screenshot every screen (light/dark, 360dp, font 1.3, long Vietnamese) and compare with the preview: spacing rhythm,
   type, chrome count, "does it look expensive". Fix defects; remove anything that is not needed on a main screen.
2. Motion and sound: intro animation, UI sounds at the right moments and levels (nothing on frequent actions), container transform + predictive back, tab capsule, large-title collapse, sheets, update dialog states, peek popup;
   reduced-motion path.
3. Performance: compiler stability reports, recomposition hot spots (library grid, editor), draw allocations, bitmap caps,
   startup (lazy AppContainer), R8 keep rules for Ink/PDF/Room/Glance. Baseline profile if a CI emulator job stays < 15 min.
4. Accessibility: content descriptions, 48dp targets, TalkBack order.
5. Clear INBOX; update HANDOFF.md; remind the user about the real keystore (only needed for Google Play).
## Done when
- [x] Every earlier Done-when re-checked; regressions fixed. Report ends with a short device test checklist.
## Log
- Session 1 (2026-12-01): reviewed CI screenshots (library, today, widgets). Fixed: Today TodoRow (check + text top-aligned,
  row padding, multi-line to-dos no longer crowd), AgendaRow (top-aligned time/dot, more row spacing); widgets
  (user report): `textStyle`/mock `sp` cap the system font scale at 1.15 (`systemScaleCap`, the widget's own size slider
  still applies), week widget shows up to 2 labels each wrapping 3 lines, tighter number box + vertical padding so the 110dp minimum fits 2 label lines, month cell's only label wraps 2 lines, mock hint centred.
  Checked: release minify keeps (libs ship consumer rules; serializers kept), AppContainer heavy deps are lazy,
  icon contentDescription=null only where the parent has semantics. User asked for grey theme + old palettes → new P16.
- REMAINING (next session, Opus): (1) screenshot sweep of editor/settings/sheets/update/peek at 360dp font 1.3 light+dark
  vs preview; (2) motion/sound audit (container transform + predictive back, reduced-motion path, sheet springs);
  (3) Compose compiler stability report (`-P plugin...reportsDestination`) for library grid + editor chrome, fix unstable
  params; (4) baseline profile only if an emulator CI job stays < 15 min; (5) TalkBack order on library/today/editor dock;
  (6) re-check every earlier Done-when and end the report with a device test checklist.

- Session 2 (2026-12-01): (1) CI screenshot sweep (editor dark, settings, update dialog, library/options at 360dp font 1.3
  dark): matches the preview; only the debug-build frame HUD ("ms · strokes") shows in editor shots, release builds hide it.
  (2) Motion: every animation checks reduced motion except UpdateDialog.animateContentSize, now skipped when reduced;
  sheets use M3 springs (follow system animator scale). Sounds: no change, slots are the user's P12 picks.
  (3) Compose reports: 218/219 composables skippable (strong skipping); only java.time params were unstable ->
  `app/compose_stability.conf`. Reports on demand: `./gradlew compileDebugKotlin -PcomposeReports`. Library grid and
  editor chrome had no unstable params. (4) Baseline profile skipped: no emulator CI job. (5) TalkBack: large titles are
  headings (section headings already were); dock order follows the visual row. Gotcha: Maven Central returned 429 in the
  session, so tests ran on CI only.
  Device test checklist: draw fast with stylus (no lag), open/close a doc (container transform + predictive back),
  turn on "Giảm hiệu ứng" and check the update dialog/sheets don't slide, TalkBack swipe through Thư viện, Hôm nay
  rows with long multi-line to-dos, widgets at system font 1.3, install the update over the previous build.
