Status: DONE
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
- [x] Unit tests: drop target by finger position and fling for 360 dp and tablet widths; old `DockPos` strings parse; favourites round-trip through backup
- [x] Unit tests: synthetic pen with known `ka, kb` and 0.3 mm noise: after calibration the mean error over tilts 0–55° and all azimuths is under 0.35 mm (v1 on the same data is reported next to it); no tilt spread → identical to v1; switch off → identical matrices to v1
- [x] Unit test: within one stroke the correction changes by less than 0.1 mm between consecutive events for a tilt change of 20° in 200 ms
- [x] Existing P19b, P28, P29 pen and gesture tests pass unchanged
- [x] Compose test: grip drag starts without long-press; reorder and hide survive recreation; first stroke outside the popover is kept
- [x] Contact sheet: dock at all four edges and floating, popover, reorder state, light + dark, 360 dp and landscape
- [x] CI green, `[deploy]`, release/notes.md rewritten

## Not now
- Stroke smoothing or shape correction, new brush types

## Log

### 2026-12-25
**Changed**
- Offset maths: `core/model/TiltOffset.kt` (lean, ridge fit, follower), `PenGrips.kt` (3 grips × 4 rotations). Runtime: `input/TiltAim.kt`,
  called by `InputFeed`; the eraser, object tools and hover ring use the same class from `InkSurfaceView`.
- `InkSettings.stylusOffset/fingerOffset` are already resolved for the grip and rotation in use (`InkPrefs.flow` combines `DisplayRotation`).
  Old values migrate once (`GripMigration`); the old keys stay.
- Dock: `DockMath` (drop/fling), `DockMove` (drag state), `TileLift` (reorder/hide), `TileGestures`, `EditorDock` (popover, "Ẩn" zone, bubble),
  `DockController` (session state first, disk behind). `BrushSheet`/`MindSheet` became popover panels.
- Calibration: tilt step (`LeanSession`, `LeanBoard`), grips, rename, two columns in phone landscape.

**Measured** (synthetic pen, 0.3 mm noise per axis, 200 calibrations): mean error v1 1.642 mm → v2 0.333 mm.

**Chosen where the spec was open**
- Tilt spread = largest angle between pen directions, so leaning left and right at the same tilt counts.
- On top of the 120 ms low-pass the shift moves at most 0.09 mm per event; that is what guarantees the 0.1 mm rule at 60 Hz.
- The edge a dock is leaving keeps it 44 dp longer: the grip sits in a corner, and sliding along the bottom must not flip it sideways.
- An empty grip starts from the calibrated one of that rotation. Pen offsets are not in the backup (they belong to the device).
- Outside `Touches`: 2 lines in `AppContainer.kt` (dock in the backup), P18/P32 tests now render the panels.

**Gotchas**
- Do not pass a local function reference (`::use`) to a composable: it compares equal across recompositions and goes stale. Use a lambda.
- `P15ImageDocTest.photoEditor*` failed in `scripts/check.sh` before this phase too: only a recording run draws the page. The test now draws it itself.

**Not tested**: a real pen. The popover stroke test uses the eraser, because Ink's native library does not load under Robolectric.

### Báo cáo
Đã làm: thanh công cụ có tay nắm, bút yêu thích, bảng chỉnh cạnh thanh; offset bút theo độ nghiêng, kiểu cầm và hướng màn hình; "Canh nhanh".
Đã kiểm tra: unit và compose test, sheet ảnh, CI xanh ở 34048f0 (gồm P37 và P38), APK phát hành 2026-12-25 00:32 UTC.
Chưa thử được: bút thật trên máy thật. Cậu cần làm: cập nhật app, hiệu chỉnh lại bút, thử thanh công cụ.
Tiếp theo: P39 · Học bằng chữ và băng che · Opus 5.6 · low.
