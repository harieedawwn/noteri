# How the old app (legacy-web/) behaves — reference for parity

Checked by the manager on 2026-12-01 by running legacy-web in headless Chrome (390×844) and reading its code.
Run it yourself: `cd legacy-web && python3 -m http.server 8765` then open http://127.0.0.1:8765 (pdf.js loads from a
CDN, so PDFs may not open offline). Function names below are in legacy-web/js/*.js (dense code: grep, don't read whole files).

## Splash (index.html line 7–8, css/app.css #splash rules ~155–200)
Cream screen → a disk pops in (600ms spring) → the backpack builds from its parts (body, flap, straps, clasp, pocket,
staggered from 300ms, rising with a spring) → a sheet of paper slides up out of the bag → the ink squiggle on it draws
itself (stroke-dashoffset) → the wordmark "NOTERI" drops in letter by letter → an orange underline grows from the left.
Exit: a circular clip-path shrinks (550ms) revealing the home screen. Logo geometry: docs/spec/brand-and-sound.md.

## Home (02-home.js, 03-drag.js)
- Title, gear, search ("Tìm trang, PDF, thư mục", "Không tìm thấy kết quả."). Sections Thư mục (pockets) and Tệp with
  chips Tất cả / Trang / PDF. Sort Mới nhất / Cũ nhất / Tên A–Z. Relative times ("Vừa xong", "5 phút trước", "2 ngày trước").
- Folder menu: Đổi tên, colour ("Màu tùy chọn"), **icon** ("Chọn biểu tượng"), Xuất (backup), Xóa thư mục.
- Long-press drag with FLIP reorder (`bindDrag`, `dragTick`, `flipList`); drop onto a folder moves in ("Đã chuyển vào …");
  dragging an item to the top edge inside a folder moves it up a level (`dragUpLevel`, "Đã chuyển ra …", root is "Ngoài cùng").
- `pinchHome`: pinch changes the column count. `hintFab`: none needed in v2.

## Create sheet (`fabMenu`, `newPage`)
Trang mới (ratio 4:3 / 3:4 / 16:9 / 9:16 / 1:1, paper Trắng / Kẻ ngang / Ô vuông, **line density Thưa / Vừa / Sát**,
11 paper colours including a dark board #2B2B2B, optional name), Ghi âm (hold = quick record; tap = recorder or upload),
Giấy note (typing + images only), Nhập PDF, Thêm ảnh (draw on a photo), Thư mục.

## Editor (07-editor.js, 10-gestures-draw.js)
- Top bar: back, title (tap = Đổi tên), Hoàn tác, Làm lại, **Khóa trang vào giữa** (locks panning so the page stays
  centred, zoom still works), **Vừa khung** (fit page to screen).
- Dock (08 `tools`): Chọn, Bút, Bút dạ, Tẩy, Chữ, Ảnh, Ghi chú (sticky note object), Sơ đồ tư duy. A small dot under
  pen tools shows the current colour. Tapping the selected tool again opens its popup: live stroke preview, 5 size
  presets + slider, 12 colours + "+" custom + "Chọn màu khác", **"Lưu màu hiện tại"**, "Độ mượt nét" slider.
- Lasso (`lq*`): select, move, ungroup, delete, revert. Hold-to-shape (`hs*`) with a ghost preview before committing.
- Object bar (09 `bar`): Màu, **Độ mờ**, **Chữ lớn lên / Chữ nhỏ lại**, **Lên trên / Xuống dưới**, Lật ngang / Lật dọc,
  **Khóa**, Nhân bản, Xóa, **Gộp nhóm** (named groups "Tên nhóm…", "Màu nhóm").
- Mind map (08 `mm*`): node "+" buttons add child/sibling, drag a node to reparent (ghost), edge bar with
  **Đường thẳng / Đường cong / Đường gấp khúc, Đầu mũi tên, Độ dày mũi tên, Màu mũi tên, Xóa mũi tên**, Sắp xếp tự động.
- Snap: "Mức hít căn chỉnh" Tắt (Tự do: no snapping at all) / Vừa / Tối đa.
- Text: "Nhập văn bản…" placeholder; text appears exactly where tapped.
- Save errors: "Không lưu được. Bộ nhớ có thể đã đầy."

## PDF (11-pdf.js)
Lazy page render with eviction (`evict`, `pump`, `job`), fling with momentum, **magnet** (snaps to the nearest page
after a fling), thumbnails rail, object thumbnails.

## Audio (04-audio.js, 05-export.js)
Recorder with pause, audio cards with play/pause and **Nghe thử**, delete confirm ("Xóa bản ghi này?"), errors for no
micro / no permission, export of recordings (AAC in MP4), MIDI→WAV (dropped in v2).

## Settings (04 `settings`)
Giao diện Sáng / Tối / Xám, Màu chủ đạo, Giao diện kính (4 sliders; dropped in v2), ảnh nền màn hình chính, Tắt animation,
Chống chạm nhầm bằng tay ("Sau khi đã dùng bút cảm ứng, ngón tay chỉ cuộn và thu phóng, không vẽ."), Giữ màn hình sáng
khi đang viết, Giấy note mở sẵn chế độ gõ chữ, Mức hít căn chỉnh, Sao lưu tất cả, Phiên bản.

## Gaps found in the new app (string check on 2026-12-01; P11 must verify in code, not just strings)
Object bar: Độ mờ, Chữ lớn/nhỏ, Lên trên/Xuống dưới, Khóa, Gộp nhóm + named group colour. Paper line density
(Thưa/Vừa/Sát) and the dark board paper colour. Move up a level / "Ngoài cùng". Folder icon chooser. "Lưu màu hiện tại".
Editor "Khóa trang vào giữa" and "Vừa khung". Arrow/edge line styles + heads + width. Audio "Nghe thử" in the recorder.
Rename from the editor title. PDF magnet snap after fling. Relative times on items.

## Second walkthrough (2026-12-02, headless Chrome + beautified code) — details that matter
- **Cursor mode** (`sel` tool, 08-tools-mindmap.js ~line 690): tapping "Chọn" while active toggles `compact`; compact dock
  shows only the cursor button. In cursor mode one finger pans the page (10-gestures-draw.js: `P.pan`), holding still
  350ms starts a lasso (`P.lqT`), tapping objects selects them, double tap = fit (`fitPg`), locked objects pan.
  New pages open in cursor + compact mode. The dock itself is draggable by its cursor button (drop at an edge = vertical).
- **Palm rule**: once a stylus was seen (`T.stylus`), finger touches never draw; they pan/zoom (old setting text).
- **Two-finger tap = undo, three-finger tap = redo** (`taps` + `tapT0`, < 260ms, movement < 10px).
- **Text tool**: first tap shows a ghost "Nhập văn bản…" at the point; tapping the ghost creates the text box.
- **Highlighter** (`hl`, called "Bút dạ" in the old app) uses hold-to-straighten (`hsInit`), drawn on a separate canvas
  with `mix-blend-mode: multiply` — but images are DOM elements above it, which is why it washed uploaded images.
- **Eraser popup**: "Từng phần" (partial) and "Cả nét" (whole stroke) + size.
- **Mind map** (`mm*`): tap empty = node (edit text), "+" under a selected node adds a child, an edge handle links nodes,
  dropping a node on another groups them ("Tên nhóm…"), popup: line style (thẳng/cong/gấp khúc), arrow head, thickness,
  node colour, "Sắp xếp tự động". Node object bar: A− A+, 8 colours + custom, duplicate, front, back, lock, delete.
- **Recorder** (04-audio.js `recHold`): hold to record, slide left ≥ 56px cancel, slide right ≥ 56px lock, tap < 320ms = lock;
  locked UI: Xóa / Lưu / Nghe thử; then name it; it becomes an audio card in the library.
- **Settings sheet** (one long sheet): Nền sáng/xám/tối + hue bar + "Độ đậm của sắc trên nền", palettes, ảnh nền,
  chống chạm tay, giấy note mở sẵn gõ chữ, hít căn chỉnh (Tắt/Vừa/Tối đa with explanations), cỡ chữ khi gõ, sắp xếp file,
  rung, tắt animation, giao diện kính, giữ màn hình sáng, sao lưu.
