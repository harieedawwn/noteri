Status: CLAIMED 2026-11-30T23:19Z
Needs: P04
Touches: app/src/main/java/vn/noteri/feature/editor/objects/**, app/src/main/java/vn/noteri/feature/editor/tools/**, app/src/main/java/vn/noteri/feature/editor/select/**, app/src/test/**
Model: Sonnet 5.5 · high — many interacting gestures (select, transform handles, snapping) with edge cases
Chain: no
Deploy: no · Screenshots: ≤3
Read: docs/spec/features.md#editor, docs/spec/ink.md#tools, docs/spec/architecture.md#model

## Do
Lasso select (strokes + objects) with move/scale/rotate, duplicate, delete, recolour, copy as image; TextBox placed exactly at
the tap; images (PhotoPicker/camera, transform, flip, crop, lock); shapes + hold-to-shape (line, ellipse, rectangle,
triangle, arrow) with snap levels; arrows; mind map with tidy-tree "Sắp xếp tự động"; Giấy note kind (typing mode, text 1.5×).
Each object type = 1 file + ObjectRegistry line; every action undoable.
## Done when
- [ ] Tests: shape recognition, rotated hit tests, snapping, mind-map layout. Screenshots: selection, mind map, giấy note.
## Log
