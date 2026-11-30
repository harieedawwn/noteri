Status: PARTIAL
Needs: P02
Touches: app/src/main/java/vn/noteri/core/{model,data}/**, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/core/design/components/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · medium — CRUD + lists from a precise spec and preview; P11 (Opus) does the final taste pass
Chain: no
Deploy: no · Screenshots: ≤4
Read: docs/spec/architecture.md#model, docs/spec/features.md#library, docs/DESIGN.md, preview artboard Main (Thư viện)

## Do
Room (Folder, Doc, Page + DAOs, exportSchema, migrations dir), file store (atomic writes), repositories.
Library page exactly as DESIGN.md "Screens": search field → search screen, "Thư mục ›" shelf of FolderPocket, "Gần đây"
staggered grid of PageThumb with filter chips; folder screen (large title = folder name, pockets for subfolders, grid of
thumbs); create sheet from "+"; ⋯ menu actions (rename, paper colour, duplicate, move, delete + undo; "Ghim ra màn hình
chính" stub until P09); drag reorder + drop on pocket; pinch 2↔3 columns; empty states.
`ThumbnailProvider` interface: this phase renders paper colour + pattern + typed title only; P04 plugs in ink, P06 PDFs.
Opening a thumb → Editor(docId) with sharedBounds("doc-<id>") (editor stub shows the page full size and reverses on back).
## Done when
- [x] CRUD/move/reorder/undo persist across restart (tests); search is diacritic-insensitive (test).
- [x] Screenshots with 40 items + long Vietnamese titles, 360dp, font 1.3, light/dark: nothing clipped, chrome minimal.
## Log
- Done: Room (folders/docs/pages, schema in app/schemas), DocFiles atomic writes, LibraryRepository (CRUD, move, duplicate,
  soft delete + undo, purge, reorderDocs), diacritic-insensitive search, Library/Folder/Search screens, create sheet,
  ⋯ menus (rename, paper, duplicate, move, delete+undo; pin = "Sắp có"), pinch 2↔3 columns, ThumbnailProvider
  (LocalThumbnails), sharedBounds doc-<id> to EditorStub. Tests: LibraryRepositoryTest, LibraryLogicTest. CI green.
- REMAINING: drag-to-reorder in grid (repo.reorderDocs + SortMode.MANUAL ready, no gesture/UI) and drop onto a
  FolderPocket to move (repo.moveDoc ready). Sort option UI lives in Settings → Thư viện (P10).
- Gotchas: Maven Central returned 429 locally, so tests/screenshots were verified via CI only. Added icons to Icons.kt,
  Sizes.ring/ringBold/sheetMaxWidth to Dimens.kt, LargeTitleGridScaffold (extracted LargeTitleChrome), HomeScreen takes
  a `library` slot. Search matches titles/folder names only (typed note text after P04/P07). PDF/Ảnh/Ghi âm tiles show "Sắp có".
