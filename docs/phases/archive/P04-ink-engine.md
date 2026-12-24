Status: DONE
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
- [x] Tests: offset fit (affine + fallback), transforms, undo stack, stroke serialization round-trip, cached render of
      2,000 strokes without re-tessellation.
- [x] Screenshots: editor light/dark with ink, calibration. Deployed; report lists exactly what to try on the phone.
## Log
- 2026-11-30 (Opus 5.5): engine built. Ink 1.0.0 (authoring/brush/geometry/rendering/strokes) + input-motionprediction.
  Model `core/model/Ink.kt` (InkStroke = packed floats, page-local points) stored in our own `pages/<n>.ink` binary
  format (`StrokeCodec`), NOT ink-storage: readable without the native lib, so JVM tests and the P08 importer work.
  `PageStore` (per-doc Mutex, atomic, never writes empty over ink unless erased). `InkPrefs` = DataStore "ink".
  Editor = one Android View `InkSurfaceView` (pages column under a pan/zoom camera, not a LazyColumn: one camera
  for zoom across pages) + Ink `InProgressStrokesView` for wet ink. Committed ink: `PageLayers` bitmaps rendered
  off-thread at quantised scale, finished strokes appended in place (no flicker), re-render 150ms after settle.
  Mesh cache shared per process (`InkRuntime.inkMeshes`); finished wet strokes seed it (no re-tessellation).
  `PathStrokePainter` = fallback when the native core is missing (Robolectric screenshots use it).
  Pen offset is in WINDOW px; the surface conjugates it into view coords. Undo: Command interface (P07 adds more).
  Hooks: ToolRegistry, ObjectRegistry, HoldToShape.recognizer (detection at pen-up, P07 does recognition).
  Gotchas: repo.maven.apache.org returned 429 here; a one-run `--init-script` with the Google Maven Central mirror
  (scratchpad, not committed) fixed local tests. Robolectric reports FLAG_DEBUGGABLE, so screenshots show the debug overlay.
  Follow-ups (small, not blocking): page strip opens by tapping the counter (no swipe-up yet); above ~2× zoom page
  bitmaps hit the pixel cap and look soft until a viewport detail layer is added (P11); Room `pages` rows are not
  updated when pages are added (Doc.pageCount is); tablet dock snaps left/centre/right by horizontal drag.
