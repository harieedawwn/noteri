Status: CLAIMED 2026-12-02 10:43 UTC
Needs: P17
Touches: app/src/main/java/vn/noteri/feature/editor/canvas/**, app/src/main/java/vn/noteri/feature/editor/input/**, app/src/main/java/vn/noteri/feature/editor/tools/{PenTool.kt,HighlighterTool.kt,EraserTool.kt,BrushSheet*.kt}, app/src/main/java/vn/noteri/feature/editor/select/**, app/src/main/java/vn/noteri/feature/pdf/**, app/src/test/**, release/**
Model: Opus 5.5 · medium — rendering pipeline + writing feel: perf and taste trade-offs no spec fully pins down
Chain: no
Deploy: yes (the user must feel the pen) · Screenshots: ≤4
Read: docs/spec/v3/ink-quality.md (all), docs/spec/ink.md#input-pipeline, feature/editor/canvas (current PageLayers/PageRenderer)

## Do
Everything in ink-quality.md: RenderNode/Picture page layers (crisp at any zoom, latency unchanged), One Euro smoothing,
custom "Bút mực" brush behaviours, invisible micro-refine, "Làm thẳng dòng"/"Làm gọn" lasso actions, smart highlighter
compositing (multiply/screen over PDF, images and paper, under pen ink), partial + whole eraser.
Measure before/after with the debug overlay and write the numbers in Log. Update release/notes.md.
## Done when
- [ ] All "Done when" items of ink-quality.md §5 pass; numbers in Log.
- [ ] Screenshots: same stroke at 1× and 6× zoom; highlight over an image with black text.
## Log
