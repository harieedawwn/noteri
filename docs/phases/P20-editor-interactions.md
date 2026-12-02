Status: CLAIMED 2026-12-02T13:16Z
Needs: P18, P19b
Touches: app/src/main/java/vn/noteri/feature/editor/ui/**, app/src/main/java/vn/noteri/feature/editor/tools/**, app/src/main/java/vn/noteri/feature/editor/input/{InputRouter.kt,MultiTapDetector.kt,Pan*.kt}, app/src/main/java/vn/noteri/feature/editor/objects/**, app/src/main/java/vn/noteri/feature/editor/select/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/main/res/values/strings.xml, app/src/test/**, release/**
Model: Sonnet 5.5 · high — porting dense legacy interaction logic; gestures must not fight pan/zoom
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v3/editor-interactions.md (all), docs/spec/legacy-behaviour.md (second walkthrough), legacy-web/js/08-tools-mindmap.js + 10-gestures-draw.js (beautify with `npx js-beautify` to read), preview artboard EditorV3

## Do
Cursor tool + compact dock, draggable/vertical dock, dock order, tool popups (dark-mode correct), MultiTapDetector +
GestureAction engine with defaults (UI comes in P23), full mind map tool, text ghost, sticky object tool, Khóa trang vào
giữa + Vừa khung, hold-to-shape for highlighter, PDF magnet. Write a parity table (legacy behaviour · new · status) in Log.
Update release/notes.md.
## Done when
- [ ] Tests: gesture detector (2/3/4 taps, double taps, no false positives during pinch), cursor-mode pan vs lasso timing,
      mind-map add child/link/group.
- [ ] Screenshots: compact dock, expanded dock + pen popup in dark mode, a mind map with 6 nodes.
## Log
