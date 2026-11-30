# NOTERI

Ứng dụng ghi chú viết bằng JavaScript thuần (không framework, không bundler): vẽ bằng bút/cảm ứng trên canvas, sơ đồ tư duy, PDF dựng lười, ghi âm, xuất ảnh/PDF, sao lưu `.noteri`. Dữ liệu lưu trong IndexedDB và localStorage của WebView.

Ứng dụng được phát hành dưới dạng APK Android (Capacitor 6, WebView). Không còn là PWA.

## Dựng APK

Workflow `.github/workflows/build.yml` chạy thủ công (`workflow_dispatch`) trên GitHub Actions. Nó chỉ chép `index.html`, `css/`, `js/`, `fonts/`, hai biểu tượng, `manifest.webmanifest`, `sw.js` vào `www/`, thêm cầu nối lưu tệp `capshim.js`, rồi dựng dự án Capacitor và xuất APK và AAB.

Khóa ký `noteri.keystore` nằm trong repo: tạo lần đầu rồi dùng lại. Đổi khóa thì không cài đè lên bản cũ được. Không xóa hay thay tệp này.

## Bản đồ tệp

- `index.html`: khung trang, nạp các tệp js theo thứ tự.
- `css/app.css`: toàn bộ giao diện.
- `fonts/`: phông Google Sans.
- `sw.js`: service worker, danh sách A là tệp bắt buộc cài trước.
- `js/01-core.js`: hằng số, giao diện chung, chủ đề màu, nạp phông.
- `js/02-home.js`: IndexedDB, tiện ích giao diện, màn hình chính.
- `js/03-drag.js`: kéo thả, sắp xếp, chuyển vào/ra thư mục.
- `js/04-audio.js`: ghi âm, MIDI sang WAV, tải âm thanh lên.
- `js/05-export.js`: xuất ảnh/PDF, tải ghi âm, hộp tiến trình.
- `js/06-backup.js`: sao lưu và khôi phục `.noteri`.
- `js/07-editor.js`: mở/đóng trình soạn, lưu, biến đổi, vừa khung.
- `js/08-tools-mindmap.js`: thanh công cụ, sơ đồ tư duy, mũi tên.
- `js/09-strokes-objects.js`: nét vẽ, hít vào dòng kẻ, đối tượng, nhóm.
- `js/10-gestures-draw.js`: cử chỉ chạm, thả đối tượng, vẽ lại khung hình.
- `js/11-pdf.js`: PDF dựng lười, ảnh thu nhỏ, bộ nhớ đệm nét mực.
- `js/12-boot.js`: khởi động, hiệu ứng nhấn, ảnh nền, service worker.
- `tools/check.js`: kiểm tra trước khi phát hành.

Mọi tệp js dùng chung một phạm vi toàn cục và nạp theo số đầu tên tệp.

## Kiểm tra

Chạy ở thư mục gốc dự án (không cần cài thư viện):

    node tools/check.js

Kết quả đúng là in `OK`.

## Quy tắc khi thêm tệp js

Mọi tệp trong `js/` phải được nạp trong `index.html` và phải nằm trong danh sách A của `sw.js`. Thiếu một trong hai thì `tools/check.js` báo lỗi, và workflow cũng sẽ không đưa tệp vào bản dựng nếu nằm ngoài các thư mục/tệp đã liệt kê.
