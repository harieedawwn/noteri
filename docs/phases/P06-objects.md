Status: TODO
Needs: P03
Touches: app/src/main/java/vn/noteri/feature/editor/objects/**, app/src/main/java/vn/noteri/feature/editor/tools/**, app/src/main/java/vn/noteri/feature/editor/select/**, app/src/test/**
Model: Sonnet 5.5 · high — many interacting gestures (select, transform handles, snapping) with edge cases
Chain: no
Deploy: no · Screenshots: ≤3
Read: docs/spec/features.md#editor, docs/spec/ink.md#tools, docs/spec/architecture.md#model

## Do
Lasso select (strokes + objects) with move/scale/rotate handles, duplicate, delete, recolour, copy as image;
TextBox (tap where the finger lands, exactly; IME-safe; font size/colour/bold); images (gallery/camera via
PhotoPicker, transform, flip, crop, lock); shapes + hold-to-shape recognition (line, circle/ellipse, rectangle,
triangle, arrow) with snap levels; arrows (straight/curve/polyline, heads, width, colour); mind map (nodes, edges,
"Sắp xếp tự động" tidy-tree layout, colours, group); Giấy note doc kind (NOTE) opening in typing mode, text 1.5×.
Every object type = 1 file + ObjectRegistry line; every action is an undoable command.
## Done when
- [ ] Tests: shape recognition on synthetic strokes, hit testing of rotated objects, snapping math, mind-map layout.
- [ ] Screenshots: selection handles on mixed content; mind map; sticky note.
## Log
