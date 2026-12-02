Status: CLAIMED 2026-12-02T10:18Z
Needs: -
Touches: app/src/main/java/vn/noteri/feature/editor/{EditorViewModel.kt,EditorScreen.kt,ui/**,tools/**}, app/src/main/java/vn/noteri/feature/calibrate/**, app/src/main/java/vn/noteri/core/sound/**, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/core/design/components/**, app/src/main/java/vn/noteri/feature/today/**, app/src/main/java/vn/noteri/nav/home/**, app/src/main/java/vn/noteri/feature/update/**, app/src/main/res/{drawable,mipmap-anydpi-v26,values}/**, app/src/test/**, release/**
Model: Sonnet 5.5 · medium — ten small fixes whose root causes are already found and written down
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v3/README.md, docs/spec/v3/fixes.md (all)

## Do
All 10 items in docs/spec/v3/fixes.md, in order. Each item gets a test where testable (undo keeps transform; calibration
paths have one subpath per stroke; UiSound uses USAGE_GAME and plays in silent mode by default; name formatting;
update capsule state machine). Update release/notes.md (plain Vietnamese, e.g. "Hoàn tác không còn nhảy trang").
## Done when
- [ ] Every fixes.md item done and listed in Log with the file changed.
- [ ] Screenshots: library 360dp with long Vietnamese titles (2 lines, nothing "…" after 1 line), calibration screen, launcher icon preview.
## Log
