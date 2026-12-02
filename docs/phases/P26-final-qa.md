Status: CLAIMED 2026-12-02T15:58Z
Needs: P21, P22, P25
Touches: anything, small diffs only
Model: Opus 5.5 · medium — whole-app taste, parity and performance review; judgment over volume
Chain: no
Deploy: yes · Screenshots: ≤10
Read: docs/spec/v3/README.md, docs/spec/legacy-behaviour.md, all P17–P25 Logs, the preview canvas page v3

## Do
1. Walk every screen (light/dim/dark, 360dp, font 1.3, long Vietnamese) against the v3 artboards; fix defects.
2. Re-run the legacy parity check end to end (legacy-web in a headless browser if available) and close gaps.
3. Performance: compose reports, editor frame times, startup; add a Baseline Profile job to CI if an emulator run fits in ~15 min.
4. Update HANDOFF.md; remind the user that a real keystore is only needed for Google Play.
## Done when
- [ ] Every Done-when of P17–P25 re-checked. Report ends with a 10-line device test checklist.
## Log
