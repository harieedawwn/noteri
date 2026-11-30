Status: TODO
Needs: P04, P07, P08
Touches: anything, small diffs only
Model: Opus 5.5 · medium — taste and perf review across the whole app; judgment over volume
Chain: no
Deploy: yes · Screenshots: ≤8
Read: docs/DESIGN.md, docs/INBOX.md, all phase Logs

## Do
1. Walk every screen in screenshots (light/dark, 360dp, font 1.3, long Vietnamese) and fix UI defects against DESIGN.md.
2. Motion pass: container transform + predictive back, pager underline, dock, sheets, snackbars; reduced-motion path.
3. Perf pass: Compose stability (compiler reports), recomposition hot spots in editor/library, allocations in draw,
   bitmap memory caps, startup (lazy init in AppContainer), R8 rules for Ink/PDF/Room. Baseline profile if an
   emulator job in CI stays under ~15 min; otherwise document why skipped.
4. Accessibility: content descriptions, 48dp targets, TalkBack order on Home/Today.
5. Clear the open INBOX items; write HANDOFF.md for future work.
## Done when
- [ ] Every Done-when in P01–P08 re-checked; regressions fixed.
- [ ] Report lists a short device test checklist for the user.
## Log
