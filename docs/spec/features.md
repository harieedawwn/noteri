# Feature list (parity with the old app + new). Phase in brackets.

## Library [P03] (DESIGN.md "Screens" is the layout source)
- Large title, gear, search field, "Thư mục ›" shelf of FolderPocket (real thumbnails peeking), "Gần đây" staggered grid
  of PageThumb (real page render: paper colour/pattern + ink) with filter chips Tất cả / Trang / PDF / Giấy note.
  "Thư mục ›" and folder screens show folders as a 2-column grid of pockets with the same look.
- Tablets: `StaggeredGridCells.Adaptive(160.dp)`.
- Create sheet from the floating "+": Trang mới (paper colour + pattern + size, defaults remembered), Giấy note,
  Nhập PDF, Ảnh, Ghi âm, Thư mục mới — equal tiles, 2 columns.
- ⋯ on a thumb / long-press: Đổi tên, Đổi màu giấy, Nhân bản, Chuyển tới…, Ghim ra màn hình chính (adds a Page widget,
  via AppWidgetManager.requestPinAppWidget), Sao lưu, Xóa. Delete = undo snackbar.
- Drag to reorder and drop onto a folder pocket to move. Sort and view options live in Settings → Thư viện
  (Mới sửa, Mới tạo, Tên A–Z, Tự sắp xếp).
- Search screen "Tìm trong ghi chú": titles, folder names, typed text in notes (diacritic-insensitive).
- Pinch on the grid: 2 ↔ 3 columns.
- Thumbnails come from `ThumbnailProvider` (P03 draws paper only; P04 plugs in real ink rendering; P06 PDFs).

## Editor [P04, P07]
Pens, highlighter, eraser, lasso (move/scale/rotate/duplicate/delete/recolour/copy as image), text boxes (font size,
colour, bold), images (insert from gallery/camera, move/rotate/scale/flip/crop/lock), shapes + hold-to-shape,
arrows (straight/curve/polyline, head styles, width, colour: old "Mũi tên" options), mind map (nodes, auto layout
"Sắp xếp tự động", colours, group), snap levels ("Hít căn chỉnh": Tắt / Vừa / Sát) for objects and lines,
paper types (Trắng, Kẻ ngang, Ô vuông, Chấm) and sizes, page add/duplicate/delete/reorder, keep screen on while
editing (setting), palm rejection, pen offset, hover cursor, two-finger undo.
Giấy note (NOTE kind): small square page, opens in typing mode, text 1.5× larger (old behaviour), handwriting allowed.

## PDF [P06] (docs/spec/pdf.md)

## Hôm nay [P05] (docs/spec/today.md)

## Audio [P08]
Record (hold the mic button in the create sheet = quick record; or a recorder sheet with waveform, pause, resume),
import audio files, playback with scrubbable waveform, rename. Audio can be attached to a notebook page as an
AudioMark (tap to play from that time). MIDI→WAV from the old app is dropped (rarely used, heavy); listed in INBOX as optional.

## Backup / restore / legacy import [P08] (docs/spec/data.md)

## Export [P10]
"Xuất PDF" and "Xuất ảnh PNG": scope Trang này / Từ trang–đến trang / Tất cả; option to include content drawn
outside the page edge ("Toàn bộ vùng vẽ"); share sheet or save via SAF.

## Settings [P02 skeleton, P10 full] (grouped list, iOS Settings style; everything removed from the main screens lives here)
Giao diện: Sáng / Tối / Theo hệ thống, màu nhấn (6 + tự chọn, palette auto-derived with contrast ≥ 4.5:1), "Giảm hiệu ứng"
(no blur, crossfades only). Thư viện: sắp xếp, số cột, hiện "Gần đây". Viết và vẽ: chống chạm tay, vẽ bằng ngón tay, độ
mượt nét, hiệu chỉnh bút, giữ màn hình sáng, giấy note mở sẵn chế độ gõ. Hôm nay và thông báo: lịch hiển thị, nhắc
mặc định, ngày bắt đầu tuần. Widget: danh sách widget đang đặt → chỉnh. Sao lưu: sao lưu tất cả, khôi phục, nhập từ
bản cũ. Ứng dụng: kiểm tra cập nhật, quyền, phiên bản, "Gửi báo lỗi" (copies diagnostics).

## Update notice + first-run permissions [P02] (docs/spec/update-and-permissions.md)
## Widgets [P09] (docs/spec/widgets.md)

## Old-app UI bugs not to repeat
Uneven tile sizes/icon positions in the create sheet; clipped wordmark on splash; translucent UI making text
unreadable on wallpapers; text placed away from the tap point; accidental text selection while drawing;
dots/artefacts from class collisions. In Compose: every text gets maxLines/ellipsis rules, every grid uses
equal-height rows, test at 360dp width, font scale 1.3, long Vietnamese titles.
