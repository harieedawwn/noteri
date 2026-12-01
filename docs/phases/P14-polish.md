Status: CLAIMED 2026-12-01 08:59 UTC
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
- [ ] Every earlier Done-when re-checked; regressions fixed. Report ends with a short device test checklist.
## Log
