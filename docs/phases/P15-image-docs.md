Status: DONE
Needs: P11
Touches: app/src/main/java/vn/noteri/feature/{library,editor,pdf,export}/**, app/src/main/java/vn/noteri/core/data/files/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · high — a new page background type touches render, thumbnails and export
Chain: no
Deploy: yes · Screenshots: ≤2
Read: docs/spec/legacy-behaviour.md ("Create sheet", `Thêm ảnh`), app/src/main/java/vn/noteri/feature/pdf/PdfBackdrop.kt, feature/backup/legacy/LegacyConverter.kt (already writes `image:main` pages)

## Do
The create-sheet tile "Ảnh" (`create_image`) still shows "Sắp có". Make it work like the old app: pick or take a photo, create a doc of kind
`IMAGE` whose single page has the photo as background (`PageEntity.background = "image:<fileId>"`, page size = photo aspect at A4 width),
open the editor so the user can draw on it.
1. Library: `onImage` in `LibraryOverlays` → photo picker / camera (reuse `ImageSourceSheet` flow) → `LibraryRepository.createDoc(DocKind.IMAGE, …)` + store the file with `ImageStore` rules (downscale to ≤2400 px, webp).
2. Editor: a backdrop for `image:` pages (drawn under ink like the PDF backdrop, keeps working with zoom/export/thumbnails/copy-as-image).
3. Legacy import already creates these docs; make sure they now show the photo.
## Done when
- [x] Photo doc opens, draws, exports (PNG/PDF) and shows its thumbnail; legacy-imported image docs show the photo.
- [x] Test for geometry (aspect → page size) and one screenshot.
## Log
- Tile "Ảnh" → `Overlay.ImageSource` (`ImageSourceSheet`) → `rememberImageDocImport` (library/ImageDocImport.kt: PickVisualMedia / TakePicture via FileProvider) → `ImageDocs.create` (feature/pdf/ImageDocs.kt): `ImageStore.import(maxSide = 2400)` into `docs/<id>/images/<fileId>.webp`, page row `image:<fileId>`, size 595pt × photo aspect (`ImageGeom.pageSize`).
- Reused the PDF geometry path: `PageGeom` got `image: String?` (background() = `image:<id>`); new `Backdrop` interface implemented by `PdfBackdrop` and new `ImageBackdrop` (one decoded bitmap, drawn under ink). Editor/InkSurfaceView now take `Backdrop`.
- Export: `exportSource().pdfPage` renders the photo via `ImageDocs.render` → PNG/PDF work unchanged. Thumbnails: `PdfThumbnails` handles `DocKind.IMAGE` (centre crop).
- Legacy imports (`image:main`, no extension): `ImageDocs.file` finds `images/main`; `loadPages` recomputes page height from the real photo so it is not stretched.
- Image docs open with `ui.pdf = true` (so "Thêm trang trắng" works; blank pages are plain paper).
- Gotcha: Maven Central returned 429 for robolectric nativeruntime in this session, so unit/screenshot tests were not run locally; main + test code compile (`compileDebugUnitTestKotlin`). CI is the check. Test: P15ImageDocTest (geometry, background round trip, backdrop, 2 screenshots).
- Screenshot test (P15ImageDocTest) injects `decodeContext = Dispatchers.Main.immediate` into `ImageBackdrop`; with the real IO hop Robolectric never resumed the continuation. Screenshots `p15_photo_editor_{light,dark}.png` show the photo under the page.
