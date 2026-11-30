Status: TODO
Needs: P02
Touches: app/src/main/java/vn/noteri/feature/editor/**, app/src/main/java/vn/noteri/feature/calibrate/**, app/src/main/java/vn/noteri/core/model/**, app/src/main/java/vn/noteri/core/data/files/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/test/**
Model: Opus 5.5 · medium — the core of the product: low-latency ink, gesture feel and render caching need judgment no spec fully pins down
Chain: no
Deploy: yes (the user must test pen feel and offset on the real device) · Screenshots: ≤4
Read: docs/spec/ink.md (all), docs/spec/architecture.md#performance-rules, docs/DESIGN.md#signature-moments

## Do
Implement docs/spec/ink.md except lasso/text/images/shapes (P06): editor screen with pages + paper, Ink authoring
(pressure pen, marker, highlighter), stroke eraser, tool dock + colour/size pickers, zoom/pan with cached layers and
post-settle re-render, palm rejection, hover cursor, pen offset model + Calibrate screen (match the preview artboard),
undo/redo + gestures, autosave + thumbnails, page strip, add/delete page, INFINITE paper. Leave hooks:
`ToolRegistry`, `ObjectRegistry` (empty), hold-to-shape callback.
Add a debug-only overlay (setting hidden in debug builds) showing frame time and stroke count, for the user's test.
## Done when
- [ ] Unit tests: offset fit (affine + fallback), coordinate transforms, undo stack, serialization round-trip of strokes.
- [ ] A Robolectric/benchmark-style test renders a page with 2,000 synthetic strokes from cache without re-tessellating.
- [ ] Screenshots: editor light/dark with ink, calibration screen.
- [ ] Deployed; report lists exactly what the user should try (pen latency, palm, offset calibration, zoom, eraser).
## Log
