Status: DONE
Needs: P27
Touches: app/src/main/java/vn/noteri/feature/editor/input/**, feature/editor/tools/**, feature/editor/select/**, feature/editor/ui/ToolDock*.kt, feature/editor/EditorScreen.kt (chrome overlays), feature/editor/EditorViewModel.kt (gesture/undo part), feature/settings/** (one toggle), core/data/settings/** (one key), res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · high — debugging an existing pointer state machine with many edge cases; spec is exact
Chain: ok
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §I.2–4, §I.7–8, §I.5.2, §I.9.5, §II.15, docs/spec/legacy-behaviour.md (cursor mode)

## Do
1. Two fingers pan/zoom in every tool and every state (§I.2): on a second finger, cancel whatever one-finger action is
   running (ink, eraser, object, lasso, hold timer) and go to GESTURE. Exception: a stylus is down (palm). Remove the
   200 ms takeover limit for finger input; keep it for the stylus palm case. Margin touches go to GESTURE, not IGNORE.
2. `MultiTapDetector` keyed by pointer ID, not index (§I.8.1). 2/3-finger taps work in ERASE mode too (§I.8.3).
3. Gesture undo/redo: no `GestureChip`, light haptic only, nothing when there is nothing to undo (§I.8). Fix the double
   status-bar padding of UndoSnack (§I.8.4).
4. Dock (§I.4): remove `host.drawing` driven collapse. Compact only by tapping Cursor while Cursor is active (toggle), as
   in the legacy app. Writing never changes the dock. `drawing` state must not recompose `EditorContent`.
5. Remove ShapeTool from the dock (keep in `hidden`); HoldToShape behind the new setting, default off, never for the
   highlighter (§I.7). You may add one field to `SurfaceConfig` for it; leave the rest of InkSurfaceView to P28.
6. Remove copy-as-image: SelectionBar item, action, `CopyAsImage.kt`, strings (§I.3).
7. SelectionBar follows the dock edge when the dock is on the left/right (§I.5.2).
8. 4-finger default "none"; hidden chrome comes back on system back or a top-edge tap (§I.9.5).
9. ZoomPan: reset velocity when a finger lifts mid-pinch (§II.15). Duplicating a group gives a new group id (§II.15).
   TextEditSheet/sticky: Back on a new empty sticky removes it; clearing an old sticky's text keeps the sticky (§II.15).

- From P28: with "Chế độ mượt" on (`SurfaceConfig.smooth`, `InkSettings.smooth`), the dock drops its `Modifier.material()` shadow while drawing (QA §I.6.6; ToolDock is in this phase's Touches).

## Done when
- [x] Unit tests: second finger → GESTURE from every Mode × tool; undo fires when finger 0 lifts before finger 1; 2-finger
      tap in ERASE; no chip state ever set by gestures.
- [x] Dock collapse state unchanged across 50 simulated strokes (test).
- [x] Screenshots: dock with 8 tools (portrait), dock on the right edge with SelectionBar beside it.

## Log
- 2026-12-05: all 9 items done. `InputRouter`: a finger POINTER_DOWN in any tool/state (not while a pen is down) cancels the one-finger action
  (`cancelAction()`) and goes to GESTURE; the 200 ms limit is gone; desk-margin finger touches pan, pen ones are ignored. `InputRouter.Ink` interface
  (implemented by `InkInput`) makes the router testable (`P29InputTest`, Robolectric, real MotionEvents). `MultiTapDetector` keyed by pointer id.
- Gestures: `SurfaceCallbacks.gesture()` now returns Boolean; the surface plays `CLOCK_TICK` only when something changed. `GestureChip` and
  `gestureNote` removed; UndoSnack only pads the status bar when the top bar is hidden. 4-finger default is NONE (saved maps keep their value);
  `showChrome()` on system back (`BackHandler`) or a tap on the top 24 dp strip while the chrome is hidden.
- Dock: `drawing` removed from `EditorUi` (VM no longer overrides `SurfaceCallbacks.drawing`, default is a no-op), no pill; `ToolDock(flat = smooth)` drops the
  shadow in "Chế độ mượt". ShapeTool moved to `hidden`. `HoldToShape` behind `InkSettings.holdToShape` (Cài đặt → Viết và vẽ), never on the highlighter
  (`SurfaceConfig.holdToShape`). CopyAsImage/COPY_IMAGE/strings removed. SelectionBar sits beside a left/right dock.
- ZoomPan clears the velocity tracker on every pointer join/leave. Duplicate gives copied groups a new id. New empty sticky + Back = nothing; emptying an
  old sticky keeps it (P20MindTest updated: it asserted the old behaviour).
- Gotcha: the "dock unchanged over 50 strokes" test (P29InputTest.writingNeverTouchesTheDockState) checks that the router never changes anything the dock
  reads and that `EditorUi` has no drawing field; the VM itself is not unit-constructible.
- Not done on purpose: the P28 note "shadow off only while drawing" became "shadow off whenever smooth is on", because reacting to drawing would recompose.

