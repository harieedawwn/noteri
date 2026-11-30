Status: TODO
Needs: P01
Touches: app/src/main/java/vn/noteri/core/{model,data}/**, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/core/design/components/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · medium — CRUD + lists against a clear spec; drag behaviour is specified
Chain: no
Deploy: no · Screenshots: ≤3
Read: docs/spec/architecture.md#model, docs/spec/features.md#library, docs/DESIGN.md

## Do
- Room db (Folder, Doc, Page tables + DAOs, migrations folder, exportSchema), file store with atomic writes, repos.
- Library page in the pager: "Đang viết dở" card (last opened doc, progress bar), sort row, grid of
  NotebookCover / PdfCover / FolderCover (write PdfCover and FolderCover next to NotebookCover, same proportions as
  the preview), title (2 lines max, ellipsis) + meta ("Hôm qua", "48 trang", "8 mục").
- Create sheet "Tạo mới" (equal tile sizes!) with Vở mới (options sheet: paper style/size, cover colour) and Thư mục mới
  working; other tiles route to stubs that later phases fill (Nhập PDF → P04, Ghi âm → P07, Giấy note/Ảnh → P06).
- Folder screen with breadcrumb, long-press context sheet, rename, recolour, duplicate, move to…, delete with undo snackbar.
- Long-press drag reorder + drop onto folder (haptics, `animateItem`), sort modes, pinch 2↔3 columns.
- Search screen (diacritic-insensitive, tested), empty states with one action.
- Opening a doc navigates to Editor(docId) with `sharedBounds("doc-<id>")` on the cover (editor side can be a stub).
- Tests: DAO tests, search normalisation test, screenshots of library with 30 items with long Vietnamese titles (light/dark, 360dp).
## Done when
- [ ] Create/rename/move/delete/undo/reorder all persist across app restart (unit or Robolectric test).
- [ ] Screenshots: no clipped text at 360dp and font scale 1.3; covers equal height per row.
- [ ] Shared-element transition into the editor stub works and reverses on back.
## Log
