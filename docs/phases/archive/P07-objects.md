Status: DONE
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
- [x] Tests: shape recognition, rotated hit tests, snapping, mind-map layout. Screenshots: selection, mind map, giấy note.
## Log
- 2026-12-01 (Sonnet 5.5): built. Objects = `feature/editor/objects/` (PageObject sealed + Frame/SelTransform math; TextBox,
  ImageObj, ShapeObj, ArrowObj, MindNode = one file each + `ObjectRegistry` init line; `MindMapLayout` tidy tree; `ImageStore`
  imports to `images/<id>.webp` ≤2048px). Stored in `pages/<n>.json` via `ObjectCodec` (kotlinx, a bad element is dropped and
  the original kept as `.json.bak`); PageStore only moves bytes. List order = z order (no z field). Selection = `select/`:
  `Lasso` (60% of stroke points / 3 of 5 sample points inside), `SelectionGesture` (move/scale from corner/rotate knob),
  `ObjectInput` (pen input of lasso/text/image/shape + overlay; hides held items via `InkDocument.hold` so no ghost),
  `SelectionActions` → one `EditItems` command per action (move, scale, rotate, recolour, duplicate, delete, lock, flip,
  crop, text edit, mind add + auto layout), `SelectionBar` (floating), `CopyAsImage` (PNG on clipboard via FileProvider
  `cache/editor`). Tools: Chọn vùng, Chữ, Ảnh (gallery PhotoPicker + camera TakePicture), Hình (7 modes incl. Sơ đồ tư duy).
  Hold-to-shape = `ShapeRecognition` (line, ellipse, rectangle, triangle, arrow) replaces the stroke (same id), set in the VM.
  Giấy note: opens with the Chữ tool, text ×1.5. Finger taps now select/place too (MultiTapDetector returns 1 for a tap).
  Library thumbnails now render page-0 objects. Dock scrolls sideways (8 tools fit 360dp).
  Merged over P06 (PDF): `InkDocument(initial, pdfPages, initialObjects)`, `withPaper` kept before `objects` in renderer calls.
  Gotchas: Maven Central 429 for `nativeruntime-dist-compat` blocks Robolectric locally (CI only); pure tests were run with
  JUnitCore against the compiled classes. Icons for the new tools live in `core/design/Icons.kt` (design rule: no raw dp).
  Follow-ups (not blocking): snap level, text/shape colour+size and shape mode are per-session (P10 can persist them and
  add "giấy note mở sẵn chế độ gõ" + hold-to-shape toggle); arrow polyline + head style exist in the model/renderer but the
  UI only draws straight/curved arrows with an open head; flip is horizontal only; images in library thumbnails show a
  placeholder; a pen stroke drawn over an object is drawn above it until the next re-render; export (P10) must pass
  `objects` + `ImageStore.worker` to `PageRenderer`.
