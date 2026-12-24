Status: DONE
Needs: P18, P19b
Touches: app/src/main/java/vn/noteri/feature/editor/ui/**, app/src/main/java/vn/noteri/feature/editor/tools/**, app/src/main/java/vn/noteri/feature/editor/input/{InputRouter.kt,MultiTapDetector.kt,Pan*.kt}, app/src/main/java/vn/noteri/feature/editor/objects/**, app/src/main/java/vn/noteri/feature/editor/select/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/main/res/values/strings.xml, app/src/test/**, release/**
Model: Sonnet 5.5 · high — porting dense legacy interaction logic; gestures must not fight pan/zoom
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v3/editor-interactions.md (all), docs/spec/legacy-behaviour.md (second walkthrough), legacy-web/js/08-tools-mindmap.js + 10-gestures-draw.js (beautify with `npx js-beautify` to read), preview artboard EditorV3

## Do
Cursor tool + compact dock, draggable/vertical dock, dock order, tool popups (dark-mode correct), MultiTapDetector +
GestureAction engine with defaults (UI comes in P23), full mind map tool, text ghost, sticky object tool, Khóa trang vào
giữa + Vừa khung, hold-to-shape for highlighter, PDF magnet. Write a parity table (legacy behaviour · new · status) in Log.
Update release/notes.md.
## Done when
- [x] Tests: gesture detector (2/3/4 taps, double taps, no false positives during pinch), cursor-mode pan vs lasso timing,
      mind-map add child/link/group.
- [x] Screenshots: compact dock, expanded dock + pen popup in dark mode, a mind map with 6 nodes.
## Log
- P20 done (Sonnet). New: `CursorTool` (default tool, compact dock), `StickyTool`, `MindTool` (+`MindSheet`), dock order
  Con trỏ · Bút · Bút đánh dấu · Tẩy · Chữ · Ảnh · Giấy note · Sơ đồ tư duy · Hình (Chọn vùng left the dock; the cursor lassos).
  Shapes keep their own tool at the end so nothing from P07 is lost. `ShapeMode.MIND` removed (the mind tool replaced it).
- Input: `InputRouter` got `Mode.PENDING` for a cursor-mode finger (pan unless held still 350ms → lasso, via pure `CursorHold`);
  `ObjectInput.grab` selects/moves the unlocked object under a finger. `MultiTapDetector` moved to its own file (1–4 fingers,
  stylus cancels). `GestureEngine` + `GestureMap` (`gesture_map` in InkPrefs, defaults 2→undo, 3→redo, 4→hide dock,
  double-2→fit, double-3→pen/eraser). Gotcha: a quick second tap runs the double action *after reverting* the single one
  (undo→redo, toggles toggle back) so defaults do not leave a stray undo; FIT/COLORS/CURSOR are not reverted.
- Dock: `DockPlacement`/`DockMath` (drag after long-press on the cursor, drop in the outer 22% = vertical dock on that side,
  position stored per orientation in InkPrefs `dock_portrait/dock_landscape`). Compact + vertical + colour dot under pen tools.
- Sticky = `TextBox.paper` (non-zero ARGB = square pastel paper, dark text), no new object type. Mind: "+" below a selected
  node (child via tidy layout), link handle on its right edge (`MindMapOps.link`, loop-safe), line look from the tool popup.
- Text ghost: first tap with the Chữ tool leaves a dashed "Nhập văn bản…" box, tap on it to type, tap elsewhere moves it.
- Small out-of-Touches edits: `core/design/Icons.kt` (Cursor, Sticky: DesignRulesTest forbids raw dp elsewhere),
  `EditorTokens` (dockDot, dockSideMargin), `InkSurfaceView`/`SurfaceConfig` (gestures + ghost text), `EditorViewModel`.
- Local gotcha: `P15ImageDocTest.photoEditor*` fail on this sandbox even at baseline (CI is green); maven 429s need retries.

### Parity table (legacy · new · status)
| Legacy behaviour | New | Status |
|---|---|---|
| Cursor `sel`: 1-finger pan, pinch | cursor tool, `PENDING` → pan | done |
| Hold 350ms then drag = lasso | `CursorHold` + timer | done |
| Tap object = select, drag = move | `ObjectInput.grab` | done |
| Double tap empty = Vừa khung | ZoomPan double tap (fit / 2×) | done |
| Cursor tap again = compact dock | `dockCompact`, spring + scale 0.6 | done |
| Starts in cursor + compact | `EditorUi` defaults | done |
| Dock order, colour dot, popups | `ToolRegistry`, `ToolDock`, dark checked | done (Hình kept at the end) |
| Move dock / vertical dock, per orientation | `DockPlacement`, InkPrefs | done |
| IbisPaint gestures + toast chip | `GestureEngine`, `GestureChip` | done; mapping UI = P23 |
| Mind: tap empty = node, "+" child, link handle | `MindTool`, `ObjectInput` | done |
| Mind: link style / arrow / width / 8 pastels / tidy | `MindSheet` | done |
| Mind object bar (A− A+, colours, duplicate, order, lock, delete) | existing SelectionBar + options sheet | done (P07) |
| Mind: drag a node onto another = named group | not ported; "Gộp nhóm" in ⋯ options | gap |
| Mind: moving a parent drags its subtree | nodes move alone | gap |
| Text ghost "Nhập văn bản…" | `ObjectInput.textTap` | done |
| Giấy note tool | `StickyTool`, `TextBox.paper` | done |
| Khóa trang vào giữa / Vừa khung in top bar | in the ⋯ menu + double-2-finger tap (top bar too narrow at 360dp) | partial |
| Hold-to-shape (pen, highlighter) | `HoldToShape.apply` is tool-agnostic | already done |
| PDF magnet after fling | `magnetTy` (config.magnet = pdf) | already done |

