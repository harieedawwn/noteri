Status: CLAIMED 2026-11-30T23:19Z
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
- [ ] Tests: tile math, LRU eviction by bytes, job cancellation; a generated 300-page PDF lays out without rendering all pages;
      broken/password PDF shows the error sheet.
## Log
