Status: DONE
Needs: P04
Touches: app/src/main/java/vn/noteri/feature/pdf/**, app/src/main/AndroidManifest.xml (intent filters only), app/src/test/**
Model: Sonnet 5.5 · high — rendering pipeline with caching, cancellation and memory limits: edge cases pay off
Chain: no
Deploy: no · Screenshots: ≤2
Read: docs/spec/pdf.md, docs/spec/architecture.md#performance-rules, feature/editor/canvas (how pages render)

## Do
docs/spec/pdf.md except export: import (picker + share/open intents), PdfSource with two engines, page sizes in Room, tiles +
caches + prefetch + cancellation, PDF pages as editor backgrounds under ink, "Thêm trang trống", PDF thumbnails.
## Done when
- [x] Tests: tile math, LRU eviction by bytes, job cancellation; a generated 300-page PDF lays out without rendering all pages;
      broken/password PDF shows the error sheet.
## Log
- Added `feature/pdf/`: `PdfSource`/`PdfOpener`, `PlatformPdfSource` (PdfRenderer on one thread, password -> `PdfOpenException`),
  `TileMath` (buckets 1/1.5/2/3/4x, 512 px tiles, packed keys), `BytesLru`, `TileScheduler` (max 2 jobs, cancels dropped keys),
  `PdfBackdrop` (low-res fit-width bitmap for visible ±2 pages + fading tiles, webp disk cache in cacheDir/pdf/<id>, skeleton
  placeholder), `PdfRepository` (SAF copy with progress/cancel, sizes into Room, load/save page geometry), import sheets,
  `PdfThumbnails` (cover = PDF page 0 + ink).
- Hooks outside Touches (minimal, needed to show PDFs): `InkDocument.geom` + blank-page insert/undo, `InkSurfaceView` backdrop
  hook (per-page heights, `withPaper=false` ink layers), `EditorViewModel` (loads geometry, owns backdrop, saves geometry),
  menu label "Thêm trang trống", `LibraryOverlays` PDF tile, `NoteriNavHost` import host, `MainActivity` + manifest VIEW/SEND filters,
  `InkThumbnails` delegates PDF.
- Gotchas: highlighter is not multiplied with PDF text (ink layer is a separate transparent bitmap; alpha 0.55 keeps text readable).
  PageStrip thumbnails of PDF docs still show blank paper. PDF pages are normalised to 595 pt wide like notebook pages.
- Tests: PdfLogicTest (tile math, LRU bytes, scheduler + backdrop cancellation, 300 pages, blank-page undo), PdfImportTest
  (copy, sizes in Room, broken/password -> error state, cancel cleans up), P06ScreenshotTest (editor light/dark, error sheet).
- P06b: `AndroidxPdfSource` (androidx.pdf-document-service 1.0.0-beta01, sandboxed PDFium; tile = `getBitmap(fullSize, region)`
  drawn into the tile bitmap). `PdfEngines.forContext(ctx)` tries it first, falls back to `PlatformPdfSource` on any failure;
  password errors are final. Not testable in Robolectric (needs the service): verify on device.
## Remaining (minor, moved to P11)
- PageStrip thumbnails for PDF docs (still blank paper); highlighter multiply over PDF text.
