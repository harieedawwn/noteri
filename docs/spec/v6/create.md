# Creating things, choosing paper, joined pages

## "Tạo mới" (`feature/library/CreateSheet.kt`, `CreateKind.kt`, `CreateIcons.kt`)
Picture: `docs/ref/v6-create-menu.jpg`. Numbers and colours: `core/design/CreateDims.kt`.
- Seven tiles of equal rank, names only: Trang, Note / Ghi âm, PDF (wide) / Ảnh, Văn bản, Thư mục (standing). Phone landscape: all standing and low, four then three.
- Each tile: radial light in its own colour, a rendered 3D object (`drawable-nodpi/create3d_*`, source `assets-src/create3d/`) over a soft shadow.
  `CreateIcons` decodes them and blurs the shadows once, at app start, off the main thread.
- On narrow phones or large font the four wide icons shrink together so every name keeps 10 dp clear.
- The icon sinks under a finger; icons rise one after another when the sheet opens (off with "Giảm chuyển động").
- "Trang" opens the setup with the last paper chosen. The recording tile takes the hold-to-record gesture instead of a click.

## Choosing a paper (`PaperStudio.kt`)
One composable for the new notebook (`NewPageSheet`), "Đổi giấy" (`ChangePaperSheet`, no page choice) and the default paper in
settings (`PaperPicker`).
- `PaperCarousel`: the notebook it makes, large (`PaperBook`: bound cover, real ruling from `PaperArt`, name, sample handwriting from
  `SampleInk` that sits on the ruling). A swipe steps through the styles; a choice below turns to it; colour, spacing, size fade over.
- `PaperStrip`: all styles in one row; a group name jumps to the style last looked at there. Ruling is zoomed so it can be told apart.
- `PaperControls`: colours in one row; spacing and pages only where they matter. "A4, nối trang" swaps the strip for the page choice in the
  same place, so nothing below moves.
- A printed form brings A4 and its own spacing; the plain paper's size and spacing come back afterwards (`restyled`).
- An existing long or square page is not offered forms: they would cut its ink (`paperStyles`).
- From 560 dp wide: preview left, controls right. On a phone held sideways the button sits beside the name.

## When a page is full
Two ways, chosen in the setup and in Cài đặt › Thư viện › "Khi viết hết trang".
- **Nối trang** (default, every size except long): pages follow each other as in a PDF. `PageFlow.needsNext` puts one blank page below the
  last when its content passes 60 % of the height, or when the reader scrolls to its end. An empty last page never makes another.
  `InkDocument.appendNext` is not an edit: nothing is dirty, undo does not know it, `updatedAt` stays. It is always at the end, so no recorded undo step
  changes its page index.
- `keptCount` = pages without the blank automatic ones at the end. Page counter, save, export and page strip use it; blank pages the
  user added are kept. Emptying such a page by undo drops it from the save, redo writes it again.
- The surface lays the new page out without clearing the tile cache (`shiftVersion` unchanged) and fades it in.
- Only notebooks flow, not PDFs, photos, quick notes or single answer sheets (`PageFlow.flows` lists the forms that go on over the page).
- **Một trang dài** = `PaperSize.INFINITE`, one page that grows. Documents stored that way open as before.
- No new storage: the mode is the paper size. A remembered endless default from before becomes A4 once (`LibraryPrefs.LONG_CHOSEN`).
