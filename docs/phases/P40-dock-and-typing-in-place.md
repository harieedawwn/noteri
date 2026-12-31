Status: CLAIMED 2026-12-31T02:13Z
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
- [ ] Screenshot test of Home at rest on Thư viện with the calendar page composed: the right edge has no pixel of it (fails before the fix)
- [ ] Tests: fold, unfold, drag while folded, reopen near each edge, new page starts open; the old test that forbids folding is replaced
- [ ] Tests: new sticky/text/mind node → typed → saved; left empty → gone; edit existing → one undo restores the old text; rotated and zoomed object lines up
- [ ] Contact sheet: dock open/folded in Sáng, Dịu, Tối; typing in a sticky, a text box and a mind node with the keyboard area shown
- [ ] `docs/spec/v6/design.md` Dock section says what is true now
- [ ] CI green, `release/notes.md` rewritten

## Not now
- Create menu and wording (P41)

## Log
