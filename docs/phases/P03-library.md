Status: CLAIMED 2026-11-30T21:52Z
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
- [ ] CRUD/move/reorder/undo persist across restart (tests); search is diacritic-insensitive (test).
- [ ] Screenshots with 40 items + long Vietnamese titles, 360dp, font 1.3, light/dark: nothing clipped, chrome minimal.
## Log
