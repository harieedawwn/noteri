Status: CLAIMED 2026-12-01T05:32Z
Needs: P10
Touches: app/src/main/java/vn/noteri/feature/{editor,library,pdf,audio}/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · high — auditing a dense legacy codebase against the new one and fixing many small gaps; checking pays off
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/legacy-behaviour.md (all), docs/DESIGN.md (bans still apply), legacy-web/js (grep only the functions named there)

## Do
1. For every feature in docs/spec/legacy-behaviour.md, check the new app's code (not just strings). If a headless browser is
   available, run legacy-web locally to see the behaviour; otherwise read the named functions.
2. Implement the gaps listed at the end of that doc in the v2 style (object bar options, group with name/colour, lock,
   z-order, opacity, text size steps, paper line density + dark board colour, move up a level / root, folder icon chooser,
   save custom colour, "Khóa trang vào giữa" + "Vừa khung", edge/arrow styles, recorder "Nghe thử", rename from editor title,
   PDF magnet after fling, relative times). Keep main screens clean: new options go into existing ⋯ menus, popups or Settings.
3. Write a table in this file's Log: feature · legacy · new · status (same / improved / added now / intentionally dropped + why).
4. Update release/notes.md.
## Done when
- [ ] Parity table complete; every "added now" has a test or a screenshot.
## Log
