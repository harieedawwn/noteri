Status: DONE
Needs: P27
Touches: app/src/main/java/vn/noteri/feature/editor/canvas/** (not SurfaceSnapshot.kt), feature/editor/objects/** (draw code only), core/model/Ink.kt, feature/pdf/PdfBackdrop.kt, feature/settings/** (one "Hiệu năng" row), core/data/settings/** (one key), app/src/test/**
Model: Opus 5.5 · high — rewrites the dry-ink cache without changing how ink looks or feels; P18 showed what a careless change here costs
Chain: no
Deploy: yes · Screenshots: ≤6
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §I.6 and §II.2/§II.10/§II.15, P19b Log

## Do
1. Measure first: a JVM/Robolectric test that appends 200 strokes at fit, 3× and 6× and records the time and allocated
   bytes of the cache path. Keep it as a regression test (fails if a stroke append re-renders more than its dirty tiles).
2. Replace the whole-page bitmap in `PageLayers` with tiles (512 px at the current zoom bucket, LRU bounded by
   1/8 memoryClass, only tiles that intersect the viewport ± one tile). Lift of the pen: draw the new stroke into the
   tiles it touches, off the main thread, then swap. Pan/zoom: scale existing tiles until the 200 ms settle, then render
   missing ones. Keep `PageLayers` behind a constant (`RenderCache.TILED = true`) so the old path is one line away.
3. Objects (notes, text, images, mind map) get their own cached layer; a page with objects still appends strokes
   (§I.6.2). Highlighter `saveLayer` limited to the bounds of the visible highlight strokes (§I.6.1, §I.6.5).
4. Eraser: no version bump or rebuild per MOVE; hide erased strokes in the view and commit at UP; CANCEL restores
   (§I.6.3, §II.10). Apply the pen offset to eraser points exactly like the ink path does (§II.10).
5. `StrokeMeshCache`: no global lock on the draw path (§I.6.4). Viewport culling for strokes, objects and paper dots
   (§I.6.5). Hover: invalidate only the old+new cursor rect. `PdfBackdrop`: no tile jobs or fades while a gesture runs.
6. `InkSurfaceView.config` setter returns early when nothing changed; recreate the brush only when brush fields change
   (§I.6.6). Refit the scale on rotation (§I.5.4); fix ViewState restore units (§II.15); clean up in onDetached (§II.15).
7. Thread safety (§II.2): object renderers must not share mutable Paint/Path/Rect across threads (per-thread instances
   or locals); `InkStroke.bounds` safe to read from several threads.
8. "Chế độ mượt" setting (see README decisions): ±0 neighbour pages cached instead of ±1, no tile fades, no shadow on
   the dock while drawing, background work (recognition, thumbnails, widget refresh) waits until the editor closes.
   Ink resolution never drops.

## Done when
- [x] At rest, screenshots at 1×, 3× and 6× match the pre-change renderer (pixel diff ≤ 1% on edges, no visible pixels).
- [x] The append test shows constant cost per stroke regardless of zoom; no full-page bitmap is allocated at 3×+.
- [x] Erasing a 500-stroke page does no rebuild until UP (test).
- [x] Wet ink code untouched (`git diff` shows no change in the input/brush path).
- [x] Report says plainly that smoothness was not felt on a real device.

## Log
2026-12-05 (Opus 5.5) — done.
- `TileLayers` (canvas/) replaces the whole-page bitmap: 512 px tiles at the zoom bucket, visible ± 1 tile (± 0 while a
  gesture runs), LRU over 1/8 memoryClass. Pen lift: `append` copies only the touched tiles and draws the stroke off the
  main thread, the stroke shows as a per-tile vector overlay (`Tile.pending`) until the swap, so no flicker. Rescale only
  after settle; old-bucket tiles stay as fallback. `RenderCache.TILED = false` → `LegacyPageCache` over the untouched
  `PageLayers` (one-line rollback). `PageCache`/`PageFrame`/`PageSource` in RenderCache.kt; InkSurfaceView just fills a frame.
- Objects: kept in the same tile (paper → objects → highlights → pens must blend in one bitmap) instead of a separate
  layer; what mattered (§I.6.2) is that append now also runs on pages with objects — it does.
- `PageRenderer`/`ObjectRegistry.drawAll` take a clip (page pts): strokes, objects, lines/dots outside are skipped;
  highlighter `saveLayer` is bounded to visible highlight bounds (also the per-frame PDF highlight layer).
- Eraser (`SurfaceEraser`): hides strokes / keeps a cut list as a preview, invalidates only tiles under them, commits at
  UP (`eraseLive`+`eraseEnd` or one `ReplaceStrokes`), then `cache.advance` adopts the preview tiles (no re-render).
  CANCEL restores (flag set in `InkSurfaceView.onTouchEvent`, so `input/` stays untouched). Pen offset of the tool that
  went down is applied to eraser samples. Takes a small `SurfaceEraser.Host` now (testable).
- `StrokeMeshCache` lock-free (ConcurrentHashMap); `InkStroke.bounds` PUBLICATION; object renderers use `PerThread`
  scratch Paint/Path/Rect. Hover ring is its own child view (`HoverRing`), so hovering never redraws the page.
- `config` setter returns on equal config; brush recreated only when ink/colour/size/smoothing change; offsets only
  when they change. Rotation keeps zoom-to-fit ratio and centre (`refit`). ViewState restore clamps the multiple, not
  px/pt. onDetached removes runnables and releases the cache.
- `PdfBackdrop`: `gesturing` (new defaulted `Backdrop` property) → no re-plan within the same pages, no fades.
- "Chế độ mượt" (`smooth_mode`, default on for low-RAM / < 4 GB): Viết và vẽ page row; ± 0 neighbour pages; no PDF
  tile fades; autosave is `quiet` (library row, widgets, thumbnail wait for close). Recognition already runs only when
  idle + charging, nothing to defer. Dock shadow while drawing → handed to P29 (ToolDock is its file).
- Tests: `P28RenderTest` — tiles = whole-page bitmap pixels at 1×/3×/6× (≤ 1 %, actually exact so far); 200 appends
  at 1×/3×/6× touch 1.1/1.8/2.1 tiles each, zero re-renders, no bitmap > 512²; 500-stroke page erase: no version bump
  until UP, one commit, preview tiles reused; cancel; offset; restore + rotation zoom.
- Gotchas: tests use `Dispatchers.Unconfined` for scope and render, so `Tile.busy` checks `job?.isActive` (a finished
  job is assigned after it already ran). InkSurfaceView is ~450 lines (was 422) — split it when next touched.
- Not felt on a real device: smoothness at 3×–6× zoom, stylus hover, PDF pan.
