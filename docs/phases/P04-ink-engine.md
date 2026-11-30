Status: CLAIMED 2026-11-30T22:19Z
Needs: P03
Touches: app/src/main/java/vn/noteri/feature/editor/**, app/src/main/java/vn/noteri/feature/calibrate/**, app/src/main/java/vn/noteri/core/model/**, app/src/main/java/vn/noteri/core/data/files/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/main/java/vn/noteri/feature/library/thumbs/**, app/src/test/**
Model: Opus 5.5 · medium — the product's core: low-latency ink, gesture feel and render caching need judgment no spec pins down
Chain: no
Deploy: yes (the user must test pen feel and offset on the real device) · Screenshots: ≤4
Read: docs/spec/ink.md (all), docs/spec/architecture.md#performance-rules, docs/DESIGN.md (Editor, Motion), preview artboards Main (editor) + Calibrate

## Do
docs/spec/ink.md except lasso/text/images/shapes (P07): editor (pages, paper colours/patterns, top bar, floating material
tool dock), Ink authoring (pressure pen, highlighter multiply, marker), stroke eraser, colour/size pickers, zoom/pan with
cached layers + post-settle re-render, palm rejection, hover cursor, pen offset model + Calibrate screen (restyle the
preview artboard to v2 tokens), undo/redo + 2/3-finger taps, autosave, page strip, add/delete page, INFINITE paper.
Real ink thumbnails through ThumbnailProvider (library updates when leaving the editor). Shared `PageRenderer` usable
off-screen (thumbnails, widgets, export). Debug-only overlay: frame time + stroke count. Hooks: ToolRegistry,
ObjectRegistry, hold-to-shape callback. Update release/notes.md.
## Done when
- [ ] Tests: offset fit (affine + fallback), transforms, undo stack, stroke serialization round-trip, cached render of
      2,000 strokes without re-tessellation.
- [ ] Screenshots: editor light/dark with ink, calibration. Deployed; report lists exactly what to try on the phone.
## Log
