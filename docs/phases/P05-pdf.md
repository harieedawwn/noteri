Status: TODO
Needs: P03
Touches: app/src/main/java/vn/noteri/feature/pdf/**, app/src/main/AndroidManifest.xml (intent filters only), app/src/test/**
Model: Sonnet 5.5 · high — rendering pipeline with caching, cancellation and memory limits: edge cases pay off
Chain: no
Deploy: no · Screenshots: ≤2
Read: docs/spec/pdf.md, docs/spec/architecture.md#performance-rules, feature/editor/canvas (how pages render)

## Do
Everything in docs/spec/pdf.md except export: import (picker + share intent), PdfSource with two engines, page
sizes in Room, tile renderer + caches + prefetch + cancellation, PDF pages as editor page backgrounds with ink on top,
"Thêm trang trống", PdfCover thumbnail for the library. Plug into the editor's page renderer; do not fork the editor.
## Done when
- [ ] Test: tile math (which tiles for a viewport at a scale), LRU eviction by bytes, cancellation of off-screen jobs.
- [ ] A generated 300-page PDF (make one in the test with android.graphics.pdf.PdfDocument) opens and lays out without rendering all pages.
- [ ] Broken/password PDF shows the error sheet (test).
## Log
