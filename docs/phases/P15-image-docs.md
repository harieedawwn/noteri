Status: CLAIMED 2026-12-01T08:17Z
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
- [ ] Photo doc opens, draws, exports (PNG/PDF) and shows its thumbnail; legacy-imported image docs show the photo.
- [ ] Test for geometry (aspect → page size) and one screenshot.
## Log
