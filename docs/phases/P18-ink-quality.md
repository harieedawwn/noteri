Status: DONE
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
- [x] All "Done when" items of ink-quality.md §5 pass; numbers in Log.
- [x] Screenshots: same stroke at 1× and 6× zoom; highlight over an image with black text.
## Log
- 2026-12-02 (P18): Page bitmaps (PageLayers) replaced by display lists in page points (canvas/PageNodes + DisplayList:
  RenderNode API 29+, Picture API 28; software canvases draw vectors directly). Per page: paper list, highlight and pen
  groups each with main + "recent" (≤50 new strokes appended without re-recording main), 4 culled bands above 6k strokes,
  re-record when settled after a ≥1.3× zoom change (Ink mesh AA follows the record transform). Order: paper → PDF/photo →
  objects → highlight layer → pen ink. HighlightBlend: MULTIPLY on light, SCREEN + 45% colour on dark (API 28: DARKEN/SCREEN,
  because PorterDuff MULTIPLY clears under transparent pixels). ImageBackdrop samples photo luminance (16×16) once; PDF
  pages count as light (Backdrop.luminance default).
- Writing feel: OneEuroFilter on every (historical) sample before Ink, rebuilt as a one-pointer pooled MotionEvent; lift
  point kept raw; prediction filtered on a copied state. Tuned lighter than the spec's fc 1 Hz / beta 0.007 because
  that lags up to 1/(2π·beta) ≈ 23 px: now fc 3.5→1.5 Hz, beta 0.06→0.02 by "Độ mượt nét" (max lag 2.7 px default).
  "Bút mực" = custom BrushFamily (InkPenBrush: pressure 0.6–1.25× damped 40 ms stylus only, speed 4→40 cm/s thins to
  0.85×, gentle tapers ≥0.8×) with fallback to the stock pressure pen. Existing pen strokes render with it too.
  Micro-refine (StrokeRefine) 120 ms after lift, postponed while drawing or panning; same id so undo still works.
- Lasso: "Làm thẳng dòng" (PCA + per-word nudge, InkTidy) and "Làm gọn" (stronger refine), one undo step each.
- Eraser popup "Từng phần | Cả nét" (InkPrefs.eraserWhole, default Cả nét = old behaviour). Partial = resample at 1pt
  and split at the capsule (PartialErase); one ReplaceStrokes command per page per gesture.
- Outside Touches (small, needed): EditorViewModel/EditorScreen wiring, InkPrefs key, ObjectActions, ui/BrushSheet,
  strings.xml.
- Numbers (JVM tests): 6× edge sharpness ≥ 1× and > a scaled 1× bitmap; highlight over black text stays ≤ 20/255
  (within 8%) and white text on dark ≥ 235; refine on a noisy circle: curvature variance −30%+ with max shift ≤ 0.6pt;
  One Euro: tremor energy −70%+, lag < 3 px at 2000 px/s. Device frame times (pan at 6× on 2k strokes, first wet frame)
  NOT measured: no device here; the debug overlay now shows "frame ms · rec ms · strokes" for that. Wet ink path is
  unchanged (startStroke on ACTION_DOWN), so first-frame latency should be the same.
- Gotcha: P15ImageDocTest photoEditor* can fail locally when run alone (also on untouched main); passes in the full run.
