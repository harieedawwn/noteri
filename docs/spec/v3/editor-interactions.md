# P20 editor interactions — what the old app does (read legacy code) + gestures engine

Legacy sources (beautified copies are easy to read with `npx js-beautify`): legacy-web/js/08-tools-mindmap.js (dock,
popups, mind map), 10-gestures-draw.js (pointer logic), 09-strokes-objects.js (object bar).

## Cursor mode ("Con trỏ") — the user's favourite
Legacy: tool `sel`. Tapping it while selected collapses the dock to ONLY the cursor button (`compact`), tapping again
expands it. In cursor mode:
- one finger on empty page = pan (with momentum + edge rubber-band), two fingers = pinch zoom;
- hold still 350ms then drag = lasso selection; tap an object = select it (handles + object bar); drag = move;
- double tap empty = "Vừa khung"; locked objects behave like empty page.
New app: add `CursorTool` as the first dock item. Collapse/expand animates (other items scale 0.6 + fade, dock width
springs; see EditorV3 artboard). Entering any other tool expands the dock. Opening a page starts in cursor mode with a
compact dock (legacy default) — content first.

## Dock
Order: Con trỏ, Bút, Bút đánh dấu, Tẩy, Chữ, Ảnh, Giấy note, Sơ đồ tư duy. Small colour dot under pen tools. Tap the
active tool again = its popup (live stroke preview, 5 sizes, 12 colours + custom + "Lưu màu hiện tại", Độ mượt nét).
Long-press the cursor button and drag = move the dock; drop near the left/right edge = vertical dock on that side.
Remember position per orientation.

## Gestures engine (configurable, IbisPaint-style)
`feature/editor/input/MultiTapDetector.kt`: recognises taps by finger count (2/3/4) and double taps (2/3) on the canvas,
regardless of tool, without stealing pinch/pan: a tap = all fingers down and up within 250ms, movement < 12dp;
double tap = second tap within 300ms. Stylus never triggers gestures. Actions (enum `GestureAction`):
Hoàn tác, Làm lại, Ẩn/hiện thanh công cụ, Đổi bút ↔ tẩy, Vừa khung, Khóa trang, Mở bảng màu, Bật con trỏ, Không làm gì.
Defaults: 2 ngón → Hoàn tác, 3 ngón → Làm lại, 4 ngón → Ẩn thanh công cụ, chạm đúp 2 ngón → Vừa khung,
chạm đúp 3 ngón → Đổi bút ↔ tẩy. Stored in DataStore (`gesture_map`). A subtle toast-chip names the action that ran
("Hoàn tác") for 700ms. UI for the mapping is in P23 (Gestures artboard); this phase ships the engine + defaults.

## Mind map (missing today — the user noticed)
Port legacy behaviour: "Sơ đồ tư duy" tool; tap empty = new node (text editing starts); selected node shows a "+" below
(adds a child placed by the tidy-tree layout) and a link handle on its edge — drag the handle onto another node to link;
drag a node onto another = group with a name ("Tên nhóm…", group colour). Tool popup: link style Đường thẳng / Đường cong /
Đường gấp khúc, Đầu mũi tên on/off, Độ dày, node colours (8 pastel), "Sắp xếp tự động". Object bar for nodes: A− A+,
colours, duplicate, front/back, lock, delete (as legacy). MindNode/MindEdge models + layout already exist: wire them.

## Other legacy behaviours to match
Text tool: one tap starts typing there; a box left empty disappears (docs/spec/v6/design.md "Typing on the page").
Giấy note object (sticky) tool. "Khóa trang vào giữa" and "Vừa khung" in the top bar. Hold-to-shape for pen and
highlighter. PDF magnet snap after fling. Two-finger pan always available.
