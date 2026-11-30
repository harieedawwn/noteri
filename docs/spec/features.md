# Feature list (parity with the old app + new). Phase in brackets.

## Library [P02]
- Grid of covers (2 columns phone, adaptive on tablets: `GridCells.Adaptive(150.dp)`), "Đang viết dở" card on top.
- Create sheet "Tạo mới": Vở mới (pick paper style/size/cover colour, defaults remembered), Nhập PDF, Giấy note,
  Ảnh (draw on a photo), Ghi âm, Thư mục mới. Name can be empty ("Vở không tên" + date).
- Folders: nested, colour + icon (small set), open as a screen with breadcrumb; move in/out by drag or "Chuyển tới…".
- Long-press: context sheet (Đổi tên, Đổi màu bìa, Nhân bản, Chuyển tới…, Sao lưu thư mục, Xóa). Delete = undo snackbar.
- Drag to reorder (long-press then drag, haptic tick, other items animate aside with `animateItem`); drop on a folder
  to move in. Sort: Mới sửa, Mới tạo, Tên A–Z, Tự sắp xếp.
- Search "Tìm vở, PDF, thư mục": title + folder name, diacritic-insensitive ("giai tich" finds "Giải tích").
- Pinch on the grid switches 2 ↔ 3 columns (old app had pinchHome).

## Editor [P03, P06]
Pens, highlighter, eraser, lasso (move/scale/rotate/duplicate/delete/recolour/copy as image), text boxes (font size,
colour, bold), images (insert from gallery/camera, move/rotate/scale/flip/crop/lock), shapes + hold-to-shape,
arrows (straight/curve/polyline, head styles, width, colour: old "Mũi tên" options), mind map (nodes, auto layout
"Sắp xếp tự động", colours, group), snap levels ("Hít căn chỉnh": Tắt / Vừa / Sát) for objects and lines,
paper types (Trắng, Kẻ ngang, Ô vuông, Chấm) and sizes, page add/duplicate/delete/reorder, keep screen on while
editing (setting), palm rejection, pen offset, hover cursor, two-finger undo.
Giấy note (NOTE kind): small square page, opens in typing mode, text 1.5× larger (old behaviour), handwriting allowed.

## PDF [P04] (docs/spec/pdf.md)

## Hôm nay + widgets [P05] (docs/spec/today.md)

## Audio [P07]
Record (hold the mic button in the create sheet = quick record; or a recorder sheet with waveform, pause, resume),
import audio files, playback with scrubbable waveform, rename. Audio can be attached to a notebook page as an
AudioMark (tap to play from that time). MIDI→WAV from the old app is dropped (rarely used, heavy); listed in INBOX as optional.

## Backup / restore / legacy import [P07] (docs/spec/data.md)

## Export [P08]
"Xuất PDF" and "Xuất ảnh PNG": scope Trang này / Từ trang–đến trang / Tất cả; option to include content drawn
outside the page edge ("Toàn bộ vùng vẽ"); share sheet or save via SAF.

## Settings [P08]
Giao diện: Sáng / Tối / Theo hệ thống; accent from 6 ink colours or custom colour picker (auto-derives a palette
with contrast ≥ 4.5:1, old "Chọn một màu, ứng dụng tự phối…"); "Màu theo hình nền" (Android 12+ dynamic colour);
ảnh nền cho Thư viện (with dim slider so text stays readable). Viết và vẽ: palm rejection, vẽ bằng ngón tay,
độ mượt nét, hiệu chỉnh bút, giữ màn hình sáng, giấy note mở sẵn chế độ gõ chữ. Chuyển động: "Giảm chuyển động".
Sao lưu: Sao lưu tất cả, Khôi phục, Nhập từ bản cũ. Phiên bản + "Gửi báo lỗi" (copies a diagnostics text).

## Old-app UI bugs not to repeat
Uneven tile sizes/icon positions in the create sheet; clipped wordmark on splash; translucent UI making text
unreadable on wallpapers; text placed away from the tap point; accidental text selection while drawing;
dots/artefacts from class collisions. In Compose: every text gets maxLines/ellipsis rules, every grid uses
equal-height rows, test at 360dp width, font scale 1.3, long Vietnamese titles.
