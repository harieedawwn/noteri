# Drawing engine and pen offset

## Goals (user's words: mượt, không lag, không tuột fps, cơ chế vẽ chất lượng hơn)
- Wet ink latency: the stroke tip stays under the pen (front-buffered `InProgressStrokes`, motion prediction on).
- 120 Hz pan/zoom on a page with 2,000 strokes on a mid-range phone; no visible re-render pop during pinch.
- Pressure + tilt where the hardware reports them; smooth, stable lines at any zoom (Ink meshes are vector).

## Input pipeline (`feature/editor/input/`)
1. Raw `MotionEvent` from a `pointerInteropFilter`/AndroidView host (Ink authoring needs MotionEvents).
2. Classify: `TOOL_TYPE_STYLUS`/`ERASER` → ink; `TOOL_TYPE_FINGER` → ink only when "Vẽ bằng ngón tay" is on;
   otherwise fingers pan/zoom/scroll. Palm rejection ("Chống chạm nhầm bằng tay", default on once a stylus was
   seen): while a stylus pointer is down or hovering (≤ 300ms ago), ignore finger touches; cancel a finger stroke
   if a stylus appears within 150ms; ignore touches with `getTouchMajor` > 2× typical (palm).
3. Pen offset: apply `PenOffset` (below) to the event copy BEFORE it reaches Ink (`MotionEvent.transform(matrix)`
   on an obtained copy; recycle it). Separate profiles for stylus and finger.
4. Screen → page coordinates: inverse of the current view transform; Ink strokes store page coordinates.
5. Stylus button / eraser end → temporary eraser. Two-finger tap = undo, three-finger tap = redo.
6. Hover (`ACTION_HOVER_MOVE`, stylus only): draw a small ring where ink WILL land (offset applied), so the user
   sees the correction live. Hidden 600ms after hover ends.

## Pen offset calibration (`feature/calibrate/`, design: Calibrate artboard in DESIGN preview)
- Model: affine `x' = a·x + b·y + c`, `y' = d·x + e·y + f` in screen px, fitted by least squares from 5 targets
  (4 near corners + centre). With < 3 samples, or if the fit is ill-conditioned, fall back to pure translation
  (mean dx, dy). Stored per input type, grip and screen rotation (`pen_grips_*`), with a tilt part: `docs/spec/v5/pen-offset.md`.
- Flow: segmented "Bút cảm ứng | Ngón tay" → grid board with 5 crosshair targets, one active at a time; the
  user taps each target centre (take the ACTION_DOWN point, average 2 taps if they tap twice); show the raw hit
  as a small red dot. Then a fine-tune pad (4 arrow buttons, 0.5 px per tap, long-press repeats) with live
  readout "Ngang +3,5 px / Dọc −6,0 px", and a "Viết thử ở đây" strip that uses the offset live.
  Buttons: "Đo lại", "Lưu độ lệch". Also reachable from the editor ⋯ menu and Settings.
- Unit tests: fit recovers a known affine from noisy samples; translation fallback; identity when disabled.

## Tools (`feature/editor/tools/`, one file per tool + ToolRegistry)
Bút (pressure pen), Bút dạ (marker, uniform), Bút đánh dấu (highlighter, multiply, drawn under ink), Tẩy
(stroke eraser via ink-geometry intersection; size slider), Chọn vùng (lasso, P07), Chữ (P07), Ảnh (P07), Hình (P07).
Per tool: colour (5 defaults + custom + 6 recent), size (5 presets + slider). Dock: cursor, up to 5 favourite pens (tool + colour + size),
eraser and tools in the user's order, hidden ones under "Thêm", and a grip that drags it to any edge or floating
(`DockMath`, `DockMove`, `TileLift`). Tapping the active tile opens a popover beside the dock; a touch on the page closes it.
"Độ mượt nét" setting maps to brush epsilon / smoothing; keep the default crisp.
Hold-to-shape (new): pen held still 500ms at the end of a stroke → replace with a straight line / circle /
rectangle / arrow if the fit error is small (P07 owns recognition; P04 leaves a hook).

## Pages and view
Notebook = vertical list of pages (LazyColumn) with 16dp gaps on the desk colour; zoom 0.5×–6× with pinch,
double-tap toggles fit-width / 2×; fling with decay; rubber-band at edges. INFINITE paper = one page that grows
in 1 screen increments when ink nears the edge. Paper drawn as vector pattern per DESIGN.md.
Page strip: swipe up from the page counter shows thumbnails (cached webp) to jump; "Trang mới" at the end.

## Undo/redo
Command stack per document session (AddStrokes, EraseStrokes, Transform, AddObject, EditObject, DeleteObject,
AddPage...). Max 200 steps. Each command knows its page; undo scrolls to that page if off-screen.

## Persistence
Debounce 1s after the last change, plus on `ON_PAUSE` and on leaving the editor. Thumbnail of page 0 re-rendered
on leave (async). Crash safety: atomic writes; never write an empty file over a non-empty one without a delete command.
