Status: CLAIMED 2026-12-05T12:58Z
Needs: P29
Touches: app/src/main/java/vn/noteri/feature/pdf/** (not PdfBackdrop.kt), nav/**, feature/library/DocTransition.kt, feature/editor/canvas/SurfaceSnapshot.kt, feature/editor/EditorViewModel.kt (save/close/delete page), feature/editor/EditorScreen.kt (save hook, camera target), feature/editor/ui/PageStrip.kt, feature/library/ImageDocImport.kt, app/src/test/**
Model: Sonnet 5.5 · high — concurrency and lifecycle bugs in existing code; the report names each cause
Chain: no
Deploy: yes · Screenshots: ≤3
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §I.9, §I.10, §II.8, §II.15 (camera, PageStrip)

## Do
1. PDF (§I.10): PdfRenderer default; androidx.pdf only as fallback with a 4 s timeout, cancellable, no `runBlocking`.
   Import = copy + page count + first page size, then open; other page sizes load lazily in the background.
   `renderCover` opens page 0 only. Progress updates throttled and posted on main. Catch Throwable and leave the
   Working state. Close sources off the main thread after tile workers stop.
2. Leaving a page (§I.9.1–9.4): `launchSingleTop` + ignore a second open while one is in flight; the editor's back arrow
   pops its own route (same animation as system back, which P24 made consistent: keep that); SurfaceSnapshot work off
   the UI thread and safe when predictive back is cancelled; shared bounds fall back to a fade when the source tile is
   gone or moved; `onCleared` closes PDFs off main.
3. Save safety (§II.8): the save hook reads the latest page (rememberUpdatedState); saves are serialized (one Mutex,
   newest snapshot wins); deleting the last page clamps `ui.page`; "Xóa sạch trang" also clears objects.
4. Camera target survives Activity recreation (rememberSaveable). PageStrip thumbnails draw objects and the PDF/photo
   backdrop (§II.15).

## Done when
- [ ] Tests: a fake androidx source that never returns → import still finishes via PdfRenderer within 5 s; cancel works.
- [ ] Import of a 300-page PDF calls page-size reading only for page 0 before the editor opens (test with a fake).
- [ ] Test: two quick opens push one Editor route; back from the editor always lands on the screen it came from.
- [ ] Test: autosave and onPause racing never write an older snapshot last.

## Log
