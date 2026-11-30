TASK: v3 (sửa bóng chữ, kính mặc định/bật, hoạt ảnh nhỏ, nhẹ máy) trên nền v2: bỏ chữ trống + nút + nhấp nhẹ; giao diện kính; đổi tên cài đặt; xoá thư mục có hoàn tác; nền xám cho màu tự chọn; sửa đặt chữ trong note; chống bôi đen
STATUS: done (chưa chạy trên máy)
FILES CHANGED:
- js/02-home.js: hintFab (nhấp nhẹ nút + sau 2,5s khi trống, tối đa 2 lần, key noteri.hint {a,b}); bỏ chữ 'Chưa có gì'; ô tìm kiếm không còn placeholder
- js/03-drag.js: xoá thư mục = đánh dấu deleted + snack 'Hoàn tác', dọn sau 6,5s (bỏ confirm)
- js/04-audio.js: đổi tên 'Độ đặc của giao diện' / 'Độ đậm của sắc màu trên nền'; chip 'Nền xám' (u.d===2); công tắc 'Giao diện kính' (T.gm, T.glt, T.glb)
- js/01-core.js: cuTh có d===2 (xám, sáng hơn nền tối 0.08); bỏ hook uiTint
- js/12-boot.js: bgo() chỉ đặt --uip/--uiq; glApply(); boot dọn folder deleted
- js/10-gestures-draw.js: chữ trong note đặt đúng chỗ chạm (nx kẹp mép), bóng chữ rộng fs*6.5
- css/app.css: độ đặc qua color-mix (.doc,.q,.sbt,#ed,#stage); html.gm (kính); user-select none toàn cục; .sbx .si đen/trắng; .fab.nudge
- sw.js: noteri-v43
- v3: bóng chữ dùng class .tgx (class .tg trùng công tắc cài đặt gây dấu chấm trên chữ N); mặc định thanh công cụ KHÔNG blur, html.gm mới blur (--glb, nền --glq); hoạt ảnh chip/opt/btn/fab/slider; #bgi translateZ(0)
CAUSE: UI mất chữ/trong suốt = uiTint làm mờ --bg/--sf toàn cục (snack dùng color:var(--bg)); đã bỏ.
CHECKS: check.js OK, CSS braces OK. Not run on device.
NEXT: thử: bật/tắt kính + 2 thanh trượt, ảnh nền + kéo độ đặc, xoá thư mục + hoàn tác, chạm đặt chữ trong note, nút + nhấp nhẹ (xoá noteri.hint để thử lại).
GOTCHA: không tô trong suốt --bg/--sf/--desk toàn cục; chỉ selector cụ thể dùng --uip/--uiq/--glp.
GOTCHA: ảnh: transform=translate+rotate+scale theo kích thước gốc e._bw/_bh; chỉ rebase khi không kéo.
GOTCHA: giấy note dùng SPV(sp,true): S79/M100/L168; trang S70/M100/L140.
GOTCHA: highlight ở canvas #chl dưới chữ; màu lưu T.cs; class .cp là compact thanh tool, bộ chọn màu là .cpw.
