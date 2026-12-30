# Answer sheets and pages with their own paper

## Answer sheets
- Five papers in the group "Giấy thi": Bộ GDĐT 40/8/6 (`ANSWERS_THPT`, the old name so saved notebooks keep it), Tốt nghiệp
  THPT 18/4/6, Toán THPT 12/4/6, Học sinh giỏi 40/16/12, 50 câu A B C D. There is no menu entry: a sheet is paper.
- `core/design/paper/AnswerLayout.kt` holds the spec of each format; `AnswerSheetBuilder` turns it into one list of bubbles
  (centre, radius, group, value) in mm of A4. The print (`AnswerArt`), the filled marks (`MarkPainter`) and the tapping
  (`SheetTaps`) all read that list. Rows take the height the page has left, so bubbles are as large as the format allows.
- Print is rose, marks are dark (chalk on the board paper), like the real forms: what is filled stands out.
- A new format = one enum entry, one `AnswerSpec` line, one label in `PaperStylePicker`, its branch in `PaperArt`.

## Filling in
- A finger tap near a bubble fills the nearest one; a pen counts only while its whole track stays inside the circle, so a
  tap or a small scribble fills it and any stroke that leaves it stays ink. Works with the pen, highlighter, cursor and lasso.
  A finger pans as before when "vẽ bằng ngón tay" is off; a tap still fills.
- One choice per group. Another bubble moves the answer, the same one clears it (a scribble never clears). In part III each
  column holds a sign, comma or digit, and a number has one comma. Write boxes show the chosen digits.
- "12/18" at the right of each part's title counts answered questions (part II: all four rows; part III: any column). It is
  printed only once something is filled in.
- `Answers` (page object `answers`) stores group key → value; one per page, one undo step per tick, removed with the last
  tick. Never rename the group keys (`1.12`, `2.3b`, `3.4.2`, `s0`, `m0`): they are in saved files.
- A tick redraws only the tiles it touched (`PageCache.advance` + `invalidate`). A closed strip of tape wins over a bubble.

## Pages with their own paper
- ⋯ → "Thêm trang giấy khác" opens the paper picker and puts the page right after the current one, in notebooks and PDFs.
- `PagePaper` (page object `paper`) carries the style, size, colour and density. `PageRenderer.draw` prints it instead of the
  document's paper, so the editor, page strip, covers, widgets and exports agree. A form there always shows its header.
- Page height follows the own paper (`InkDocument.worldHeights`; in PDFs through `PageGeom`); such a page never grows on
  endless paper. Changing the notebook's paper leaves it alone. Clearing the only page keeps its paper.
- `PageObject.ofPage` marks objects that are part of the page (ribbon, paper, answers): no lasso, no snapping, no wider export.

## Not built
- Marking ("Chấm"): fill a second sheet with the key and compare. The stored keys already allow it.
