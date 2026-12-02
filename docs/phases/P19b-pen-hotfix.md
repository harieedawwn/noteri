Status: CLAIMED 2026-12-02T11:47Z
Needs: P18
Touches: app/src/main/java/vn/noteri/feature/editor/canvas/**, app/src/main/java/vn/noteri/feature/editor/input/**, app/src/main/java/vn/noteri/feature/editor/tools/**, app/src/main/java/vn/noteri/feature/editor/EditorViewModel.kt, app/src/main/java/vn/noteri/feature/editor/EditorScreen.kt, app/src/main/java/vn/noteri/feature/editor/ui/BrushSheet*.kt, app/src/test/**, release/**
Model: Sonnet 5.5 · high — mostly a git-guided revert plus one input bug; a wrong step breaks the user's favourite feature
Chain: no
Deploy: yes (the user is waiting to test the pen) · Screenshots: ≤2
Read: docs/phases/P18-ink-quality.md (Log), this file

## User report after P18 (2026-12-02, angry, top priority)
"Writing feels much worse than before. Bring the old writing feel back. Performance: no lag, no delay; slightly soft
strokes are OK when zoomed, but never visible pixels." Plus a bug (screenshot): while drawing with pen offset on, an extra
straight segment connects the ORIGINAL (un-offset) touch point to the corrected stroke; it follows the pen while drawing
and stays as a hook at the end of the stroke.

## Do
1. **Restore the pre-P18 writing feel exactly.** Reference commit `baa6d8c` (P17 done, last build the user liked).
   Remove from the live input path: OneEuroFilter, the pooled rebuilt MotionEvent, the filtered prediction copy, the
   auto micro-refine after lift (StrokeRefine on lift), and the custom "Bút mực" BrushFamily for new AND existing strokes.
   New strokes use exactly the brush, epsilon, prediction and event flow of `baa6d8c` (`git diff baa6d8c 9ca5dfc -- app/src/main/java/vn/noteri/feature/editor/input app/src/main/java/vn/noteri/feature/editor/tools app/src/main/java/vn/noteri/feature/editor/canvas/StrokePainter.kt`).
   Keep (they don't touch the pen feel): smart highlighter blend, partial/whole eraser, lasso "Làm thẳng dòng"/"Làm gọn"
   (manual only). Keep the OneEuro/refine code files but unused, behind `WritingFeel.ENABLED = false`, so nothing is lost.
2. **Fix the offset hook.** Every event that reaches Ink (DOWN, every historical MOVE sample, UP/CANCEL, and every
   predicted event) must be transformed by the same pen-offset matrix; the predictor must be fed offset events.
   Regression test: simulate DOWN/MOVE×20/UP with offset (+30,−40); every stored stroke input equals raw+offset and no
   input lies within 5px of a raw position; the last input equals the offset UP point.
3. **Rendering without lag.** Compare the P18 display-list layers with `baa6d8c` bitmap layers. If you cannot prove the
   display lists cost nothing on the main thread during pan/zoom/draw (no re-record while drawing; re-record only after
   the zoom settles, off the draw path), go back to the `baa6d8c` bitmap layers and add only this: after zoom settles
   (200ms), re-render the VISIBLE page bitmap at the current zoom bucket (1×, 2×, 3×; cap total bitmap memory at 1/6 of
   memoryClass) on a background thread and swap when ready; during gestures scale the existing bitmap. Slight softness
   while zooming is acceptable; visible pixels after settling are not.
4. release/notes.md: "Cảm giác viết đã trở lại như trước", "Sửa vạch nối lạ khi bật độ lệch bút".
## Done when
- [ ] Input path diff vs `baa6d8c` is empty except the offset fix (write the command output summary in Log).
- [ ] Offset regression test passes; existing ink tests pass.
- [ ] Deployed with [deploy].
## Log
