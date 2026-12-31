Status: DONE
Needs: none
Touches: nav/home/**, feature/editor/**
Model: Opus 5.6 · medium — gestures, keyboard and canvas meet here; feel decides
Chain: no
Deploy: yes
Read: docs/spec/v6/design.md#dock

# P40 · Dock that folds into the cursor, typing on the page

## Goal
Three things the user met on his phone (30–31/12):
1. **Library shows the calendar at its right edge**, all the time (`docs/ref/v6-bug-calendar-leak.jpg`). Cause: `nav/home/HomeScreen.kt` moves the neighbour
   page back by `SHARED_AXIS_PARALLAX`, and since the shared `Desk` no page covers it. Clip each page to its own pager slot (clip outside the `graphicsLayer`).
2. **Dock folds into the cursor.** Opening a page shows the full dock. Tap the cursor: it folds until only the cursor is left. Tap again: it opens.
   Dragging the cursor moves the dock in both states.
3. **Typing happens on the page.** Sticky note, text box and mind-map node no longer open a sheet that hides everything. The object appears on the page at once with
   the cursor in it and the keyboard up; tapping an existing one edits it in place. In his words: "tạo cái note rồi bấm vào để nhập luôn, vẫn nhìn được mọi thứ".

## Fixed
- A tap on the cursor still selects the cursor tool, and folds the dock in the same tap. Opening again keeps the cursor tool. A folded dock keeps its place on screen
  when dragged and when reopened, and never opens past the screen edge. Every newly opened page starts with the full dock.
- Fold and unfold use `Motion` (transform, alpha, clip) and "Giảm chuyển động". Nothing recomposes per frame.
- In-place text sits exactly where the canvas draws it: same font, size, wrap, colour, rotation and zoom, no jump when editing starts or ends.
- The keyboard never covers the line being typed: the page moves just enough, and comes back afterwards.
- Colour, size and bold stay reachable while typing in one slim bar directly above the keyboard, no title and no "Xong" button.
- Tapping outside, back, or changing tool ends editing and saves. One editing session = one undo step. A new object left empty disappears without an undo step.
- `TextEditSheet` goes away once nothing uses it. Quick notes from the library and text documents are not part of this.

## Done when
- [x] Screenshot test of Home at rest on Thư viện with the calendar page composed: the right edge has no pixel of it (fails before the fix)
- [x] Tests: fold, unfold, drag while folded, reopen near each edge, new page starts open; the old test that forbids folding is replaced
- [x] Tests: new sticky/text/mind node → typed → saved; left empty → gone; edit existing → one undo restores the old text; rotated and zoomed object lines up
- [x] Contact sheet: dock open/folded in Sáng, Dịu, Tối; typing in a sticky, a text box and a mind node with the keyboard area shown
- [x] `docs/spec/v6/design.md` Dock section says what is true now
- [x] CI green, `release/notes.md` rewritten

## Not now
- Create menu and wording (P41)

## Log
- Calendar leak: each pager page is clipped to its own slot. `DockFoldTest.theWaitingCalendar…` failed without the clip and passes with it.
- Dock: `DockFold` + `DockShape`; the fold only changes outline, alpha and offset. Dropping a folded dock saves where the open dock will stand. "Newly opened page" was read as a newly opened document: turning pages keeps the dock as it is.
- Typing: `TypingController` (sessions, undo, draft for autosave), `Typing` (live objects), `TypingLayer` + `TypingField` (caret, keyboard, camera), `TypingBar`. `TextEditSheet` and the text tool's two-tap ghost are gone.
- Chosen: under the cursor, and for mind-map nodes with their own tool, the first tap selects (drag, "+", colours) and the second types. A tap outside only ends typing, it starts nothing new. Stickies have no bold and nodes only a colour, as before.
- Rotated text now grows from its first line instead of from its centre, so the line being typed does not walk away.
- Gotcha: an editable layout rounds the first line's extra spacing down where StaticLayout rounds up, so the caret can sit 1 pt higher than the letters below line 1. The letters come from the canvas and do not move.
- Not testable here: a real keyboard (its animation, Telex composing, stylus handwriting into the field), feel on the phone. Keyboard insets were simulated.

**Báo cáo**
- Đã làm: Thư viện hết lộ mép Lịch. Chạm con trỏ thì dock gấp lại, chạm nữa thì mở, kéo được ở cả hai trạng thái. Giấy note, chữ và nhánh sơ đồ gõ ngay trên trang, có thanh cỡ/đậm/màu trên bàn phím.
- Đã kiểm tra: 500 test máy qua, CI xanh, APK đã phát hành; bảng ảnh dock ở Sáng, Dịu, Tối và ba kiểu gõ.
- Chưa thử được: bàn phím thật (Telex, nhịp trượt), bút viết vào ô chữ, cảm giác trên máy.
- Tiếp theo: P41 · Create menu with character, one voice for all words · Sonnet 5.6 · medium
