# PDF

Goal: open a 300-page PDF instantly, scroll at full frame rate, zoom without blur after settle, annotate with the
same ink engine as notebooks.

- Import: SAF `OpenDocument("application/pdf")`, copy into `docs/<id>/source.pdf` (progress sheet for big files,
  cancellable). Password-protected or broken → error sheet "Không mở được PDF này. Tệp có thể bị hỏng hoặc có mật khẩu".
  Also accept PDFs shared to the app (ACTION_SEND / ACTION_VIEW intent filter).
- Pages: page sizes read once and stored in Room, so the list lays out before any bitmap exists (placeholder =
  paper colour + faint skeleton lines, never a spinner).
- Rendering: tiles of 512×512 px per (page, scaleBucket). Visible tiles first, then ±1 page prefetch. Low-res full-page
  bitmap (fit-width at 1x) always kept for visible ±2 pages so zoom/pan shows something immediately; high-res tiles
  fade in (120ms alpha) over it. Cancel tile jobs that scroll out of view.
- Caches: memory LRU (bytes, ~1/6 memoryClass), disk cache of 1x page bitmaps as webp in cacheDir/pdf/<docId>/.
- Engine: `PdfSource` interface with `AndroidxPdfSource` (androidx.pdf document service) and `PlatformPdfSource`
  (PdfRenderer on a single-thread dispatcher). Pick at runtime; both must pass the same tests.
- Annotations: each PDF page is a Page with background PdfPage(n); strokes/objects stored like notebooks.
  Insert blank page after any PDF page ("Thêm trang trống").
- Text: if the engine exposes page text, offer search (P09 polish, optional). Highlighter snaps to text lines when
  text boxes are available (optional, later).
- Export (P08): rebuild a PDF with android.graphics.pdf.PdfDocument, drawing each page background at 2x render plus
  vector ink; option "Chỉ trang có ghi chú".
