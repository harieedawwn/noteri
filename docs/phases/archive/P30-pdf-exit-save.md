Status: DONE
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
- [x] Tests: a fake androidx source that never returns → import still finishes via PdfRenderer within 5 s; cancel works.
- [x] Import of a 300-page PDF calls page-size reading only for page 0 before the editor opens (test with a fake).
- [x] Test: two quick opens push one Editor route; back from the editor always lands on the screen it came from.
- [x] Test: autosave and onPause racing never write an older snapshot last.

## Log
- 2026-12-05 P30 done (tests in `P30LeaveSaveTest`, screenshot `p30_page_strip.png`).
  - PDF: `PdfEngines.open` = PdfRenderer first; androidx.pdf only if PdfRenderer rejects the file, `withTimeout(4 s)`, no `runBlocking`,
    cancellable. `PdfOpener.open` is now `suspend`. `PdfSource.pageSize(i)` added (default = `pageSizes()[i]`).
    Import reads page count + page 0 size only; other pages are stored as 0x0 rows and `PdfRepository.loadPages` (called when the editor
    opens) reads and stores them once (this is the "lazy" part; PdfRenderer does ~1 ms/page). `renderCover` reads page 0 only.
    Progress throttled to 1% steps and posted to the controller's scope (never written from IO); controller catches Throwable.
    No more `openAssetFileDescriptor` size probe (could pull a whole cloud file); `file:` URIs use File.length.
    `AndroidxPdfSource`: one Mutex for native reads and close; close runs on IO and waits for reads in flight.
  - Leaving: `nav/NavGuards.kt` (`openOnce` = ignore while top entry not RESUMED + launchSingleTop; `popOwn` pops exactly the editor's entry).
    Editor arrow no longer goes through the activity dispatcher; gesture back unchanged (same popExit transition). Widget links use launchSingleTop.
    SurfaceSnapshot: view is recorded into a Picture on UI thread, rasterized on Default in `produceState` (cancelled with a cancelled predictive back);
    live view stays until the bitmap is ready. `onCleared` closes backdrop/export/strip PDFs on IO.
    Shared bounds: `sharedBounds` already fades in/out when the counterpart tile is missing (verified, nothing to change); a moved tile just flies to its new place.
  - Save: new `feature/editor/SaveQueue.kt` (fair Mutex) wraps the whole write in `save()`; `EditorScreen` save hook uses `rememberUpdatedState` and reads
    `vm.ui.value.page`; `changed()` clamps `ui.page`; "Xóa sạch trang" on the last page = one `EditItems` undo step removing ink and objects.
  - Camera target is `rememberSaveable` in the editor and in `ImageDocImport`. PageStrip draws objects and the PDF/photo backdrop (`EditorViewModel.stripBackground`).
  - Gotcha: `P15ImageDocTest.photoEditor*` fails locally (also on a clean main, "photo was never decoded"); CI on main is green, so it looks environmental.
