Status: CLAIMED 2026-12-24T23:58Z
Needs: none
Touches: app/src/main/java/vn/noteri/feature/editor/**, app/src/main/java/vn/noteri/feature/calibrate/**, app/src/main/java/vn/noteri/core/model/PenOffset.kt, app/src/main/java/vn/noteri/core/data/settings/InkPrefs.kt, app/src/main/java/vn/noteri/core/design/EditorTokens.kt, app/src/main/java/vn/noteri/feature/settings/SettingsBackup.kt, app/src/main/res/values/strings.xml
Model: Opus 5.6 · medium — toolbar feel plus a careful change in the pen path
Chain: no
Deploy: yes
Read: docs/spec/v5/principles.md, docs/spec/v5/pen-offset.md, docs/DESIGN.md (Editor, Motion), HANDOFF.md section 4 rule 1

# P38 · Thanh công cụ thoải mái, offset bút theo độ nghiêng

## Goal
The user moves the dock anywhere without thinking, switches between their own two or three pens and a highlighter with one tap,
and ink lands where the tip is also when the grip or the screen rotation changes.

## Fixed
Dock, causes in the code: only the cursor tile drags and only after a long-press; `DockMath.drop` uses the centre of a dock almost
as wide as the phone, so reaching the side zone needs a very long drag; on drop `dx/dy` jump to 0; there is no top edge; changing a colour
opens a sheet over the page.
- A visible grip at the dock's end drags at once (touch slop only); the cursor long-press keeps working. During the drag the dock
  shrinks to a small capsule under the finger, and a soft outline shows where it will land: bottom, top, left, right, or free
  floating when dropped away from the edges. The edge is chosen by the finger, not the dock's centre. It settles with
  `Motion.settle()` from the finger's position. A fling goes to the edge it points at. Position per orientation, as now.
  `DockPos.parse` must still read old values.
- Dock content: up to 5 favourite pens (tool + colour + size, drawn as a pen tip in its colour and thickness), eraser, then the
  other tools. First start: today's pen, a red pen, the current highlighter. Tap = use. Tap the active one = popover beside
  the dock (not a sheet): colours, size slider with live stroke preview, "Lưu thành bút mới", grip choice, "Canh nhanh".
  The page stays visible and writing on it closes the popover without losing that stroke.
- Long-press a tile = pick it up: reorder, drag to the "Ẩn" zone, hidden ones live in the "Thêm" popover. Pen and eraser cannot
  both be hidden. Order and favourites are saved in `InkPrefs` and included in the settings backup.
- Drag up or down (left or right on a vertical dock) on the active pen changes its size live, with the value shown by the finger.
- Two-finger tap undo, three-finger redo and the wet-ink path stay exactly as they are, apart from the offset matrix.
- Pen offset: implement docs/spec/v5/pen-offset.md. Pure maths in `core/model`, one call site in `InputFeed`.

## Done when
- [ ] Unit tests: drop target by finger position and fling for 360 dp and tablet widths; old `DockPos` strings parse; favourites round-trip through backup
- [ ] Unit tests: synthetic pen with known `ka, kb` and 0.3 mm noise: after calibration the mean error over tilts 0–55° and all azimuths is under 0.35 mm (v1 on the same data is reported next to it); no tilt spread → identical to v1; switch off → identical matrices to v1
- [ ] Unit test: within one stroke the correction changes by less than 0.1 mm between consecutive events for a tilt change of 20° in 200 ms
- [ ] Existing P19b, P28, P29 pen and gesture tests pass unchanged
- [ ] Compose test: grip drag starts without long-press; reorder and hide survive recreation; first stroke outside the popover is kept
- [ ] Contact sheet: dock at all four edges and floating, popover, reorder state, light + dark, 360 dp and landscape
- [ ] CI green, `[deploy]`, release/notes.md rewritten

## Not now
- Stroke smoothing or shape correction, new brush types

## Log
