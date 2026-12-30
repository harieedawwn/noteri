# Creating things, choosing paper, joined pages

## "Tạo mới" (`feature/library/CreateSheet.kt`, `CreateArt.kt`)
- Tiles are neutral; the colour comes from the covers on them. `CreateArt` draws the library's own covers (`DocCover`, `NoteCover`,
  `AudioCard`, `FolderPocket`) at 150 dp and shrinks them with `Modifier.mini`, so a change to a cover shows here by itself.
- "Trang vở" is first and largest, drawn on the paper used last. "Viết ngay" makes another one in one tap; the rest of the tile and
  "Chọn giấy" open the setup. Then by use: Ghi nhanh, Ghi âm, PDF, Ảnh, Văn bản, Thư mục (`CreateKind` order).
- The recording tile takes the hold-to-record gesture instead of a click. Phone landscape: notebook left, the other six right.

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
