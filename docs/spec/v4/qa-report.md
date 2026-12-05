# Báo cáo kiểm thử QA & Yêu cầu nâng cấp Noteri (Android Native)

> **Gửi AI phụ trách phát triển Noteri:**
> Dưới đây là kết quả test thực tế kết hợp kiểm toán toàn bộ mã nguồn bản mới (`vn.noteri`) đối chiếu với bản gốc (`noteri-main` web) và chạy toàn bộ 365 unit test.
> Báo cáo ghi rõ **triệu chứng người dùng gặp**, **nguyên nhân gốc rễ đã soi trực tiếp trong code**, và **góp ý hướng xử lý**. Bạn hãy tự cân nhắc kiến trúc và cách sửa sạch, gọn, tối ưu nhất theo chuẩn của dự án nhé.

---

## 0. Những điểm mới rất tốt — CẦN GIỮ NGUYÊN (không làm hỏng)

Trước khi sửa lỗi, cần xác nhận các tính năng mới mà bản Android làm rất tốt và người dùng rất thích — **tuyệt đối giữ lại và chỉ fix lỗi kỹ thuật bên trong nếu có**:
- **Cảm giác viết độ trễ thấp** (`androidx.ink` / `InProgressStrokesView` + `MotionEventPredictor`) và nét chữ viết tay đẹp.
- **Hiệu chỉnh độ lệch chạm bút/ngón tay (Pen Offset Calibration)** (`CalibrateScreen`) — rất hữu ích, giữ nguyên tính năng (chỉ fix lỗi kỹ thuật nêu ở Mục II.14).
- **Cử chỉ chạm 2 ngón Hoàn tác / 3 ngón Làm lại** — rất tiện, giữ nguyên (chỉ bỏ thông báo popup và fix bug nhận diện ngón ở Mục I.8).
- **Tab Lịch / Hôm nay** tích hợp Google Calendar, Thời khóa biểu, Ngày quan trọng, Nhắc nhở.
- **Ghi nhanh (Quick Capture)**, **Tìm kiếm chữ viết tay (ML Kit)**, **Tự cập nhật APK trong app**, **Âm thanh UI** nhẹ nhàng, và ý tưởng **hệ thống Widget** phong phú.

---

## PHẦN I — CÁC LỖI & YÊU CẦU TRỰC TIẾP TỪ NGƯỜI DÙNG (ƯU TIÊN CAO)

### 1. Menu `+` Tạo mới (`CreateSheet`) chỉ mở nửa màn hình & màu chưa ăn theo theme của app
- **Triệu chứng**:
  - Bấm nút `+` ở màn hình chính, sheet tạo mới chỉ mở lên một nửa thay vì mở full ngay.
  - Màu sắc các thẻ vẫn là bảng màu cứng mô phỏng bản cũ, chưa thích ứng với theme/palette hiện tại của app mới.
- **Nguyên nhân trong code**:
  - `feature/library/Sheets.kt:43-57` (`NoteriSheet`): dùng `ModalBottomSheet(...)` nhưng **thiếu `sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)`**. Vì `CreateTiles` cao ~644dp (>50% màn hình), Material 3 luôn dừng ở `PartiallyExpanded`.
  - Cột bên trong `NoteriSheet` **không có `verticalScroll`** → ở màn nhỏ hoặc xoay ngang, các thẻ dưới cùng (`Thêm ảnh`, `Thư mục`) bị cắt mất hoàn toàn.
  - `core/design/CreateDims.kt:27-38` và `feature/library/CreateArt.kt:40-47, 63, 165` đang **hardcode 10 mã màu hex cố định** từ bản cũ (`0xFFD9667F`, `0xFF8A6FD8`, `0xFFE0B13E`, `0xFF2E2A33`...), không đọc `NoteriTheme.colors` (`accent`, `surface`, `surface2`, `ink`, `Tone.Dim`, 12 palette + màu thuần).
- **Góp ý**:
  - Cho `NoteriSheet` hỗ trợ mở full (`skipPartiallyExpanded = true`) và cuộn được khi màn hình thấp/ngang.
  - Để `CreateSheet` mang bản sắc của app mới: dẫn xuất màu nền/viền/icon/hình minh họa thích ứng hài hòa với `NoteriTheme.colors` (bao gồm chế độ Sáng, Nền xám `Tone.Dim`, Tối, và các bảng màu/màu thuần), vẫn giữ được độ phân biệt trực quan giữa 6 loại tạo mới.
  - Ở chế độ ngang, bố trí gọn (ví dụ lưới 3 cột hoặc thẻ ngang nhỏ hơn) để nhìn thấy hết 6 lựa chọn không cần cuộn.

---

### 2. Kéo 2 ngón tay để di chuyển / thu phóng màn hình phải hoạt động ở TẤT CẢ các chế độ
- **Triệu chứng**: Ở chế độ bút thì kéo 2 ngón di chuyển/zoom được, nhưng chuyển sang các chế độ khác (tẩy, chữ, ghi chú, ảnh, mind map, con trỏ trúng object...) thì đè 2 ngón kéo không di chuyển được màn hình (hoặc vẫn tiếp tục tẩy/chết luôn thao tác).
- **Nguyên nhân trong code** (`feature/editor/input/InputRouter.kt:70-115`):
  - `ACTION_POINTER_DOWN` hiện chỉ chuyển sang `Mode.GESTURE` từ `Mode.PENDING` hoặc `Mode.INK` (khi thời gian kể từ ngón 1 `< 200ms`).
  - Cụ thể các trường hợp đang **FAIL**:
    1. **Chế độ Tẩy (`ERASER`)** khi `drawWithFinger = true`: vào `Mode.ERASE`, không có nhánh chuyển sang `Mode.GESTURE` khi có ngón 2 → 2 ngón vẫn cứ tẩy!
    2. **Các chế độ `TEXT`, `STICKY`, `IMAGE`, `MIND`, `SHAPE`, `LASSO`** khi `drawWithFinger = true`: vào `Mode.OBJECT`. Khi chạm ngón 2, `InputRouter.kt:112-113` chạy `objects?.cancel(); mode = Mode.IGNORE` thay vì chuyển sang `Mode.GESTURE`!
    3. **Chế độ Con trỏ (`CURSOR`)** khi ngón 1 đặt trúng bất kỳ object/note/chữ nào (hoặc sau khi giữ 350ms kích hoạt lasso): rơi vào `Mode.OBJECT` → ngón 2 cũng bị đẩy sang `Mode.IGNORE`!
    4. **Chế độ Bút / Bút dạ (`PEN`/`HIGHLIGHTER`)** khi ngón 1 đặt trúng vùng lề bàn ngoài trang (`ink.start()` trả `false` → `Mode.IGNORE`), hoặc đặt ngón 2 chậm hơn `200ms` (`PINCH_TAKEOVER_MS`), hoặc dính cửa sổ 300ms sau khi nhấc bút của `PalmFilter.kt:26`.
- **Góp ý**: Giống trải nghiệm mượt của bản cũ (`10-gestures-draw.js`): ở **mọi tool mode**, hễ phát hiện 2 ngón tay cùng chạm (`pointerCount >= 2`, trừ khi đang chống chạm tay lúc bút stylus đang hạ xuống), lập tức hủy sạch thao tác 1 ngón dở dang (`ink.cancel()`, `eraser.cancel()`, `objects.cancel()`) và chuyển thẳng sang `Mode.GESTURE` (`zoomPan`) để pan/zoom tự nhiên không bao giờ bị khựng.

---

### 3. Bỏ cơ chế "Sao chép thành ảnh" khi bấm vào 1 note
- **Triệu chứng**: Khi bấm vào 1 note/object, thanh hành động hiện nút sao chép thành ảnh (`Đã sao chép ảnh`) gây thừa/dễ bấm nhầm.
- **Nguyên nhân trong code**:
  - `feature/editor/select/SelectionBar.kt:53` luôn gắn `Item(NoteriIcons.Image, R.string.sel_copy_image)` (icon giống hệt nút Ảnh trên dock, đứng ngay cạnh nút Nhân bản `NoteriIcons.Copy` và không có nhãn chữ) cho **mọi** selection kể cả khi chỉ bấm vào 1 giấy note.
  - Ngoài ra `CopyAsImage.kt:26-54` đang có lỗi kỹ thuật đi kèm (nén PNG + ghi đĩa đồng bộ ngay trên Main thread, không `recycle()` bitmap tối đa 64 MB, ngược thứ tự Z-order giữa nét mực và object, truyền sai `r, b` vào `pageW, pageH`).
- **Yêu cầu**: Bỏ cơ chế/nút sao chép ảnh khi chạm chọn note/object trên `SelectionBar`.

---

### 4. Khi đang viết KHÔNG tự động compact thanh công cụ — chỉ compact khi bấm nút Con trỏ (Cursor)
- **Triệu chứng**: Cứ chạm bút viết là thanh công cụ tự co lại thành viên thuốc rồi nhấc bút lại bung ra, gây rối mắt và làm giật khung hình.
- **Nguyên nhân trong code**:
  - `InputRouter.kt:90-91, 138-139` gọi `host.drawing(true/false)` trên mỗi `ACTION_DOWN` / `ACTION_UP`.
  - `EditorScreen.kt:247` → `ToolDock.kt:80-90` chạy `AnimatedContent(targetState = collapsed)` với `collapsed = ui.drawing` → mỗi nét chữ hoặc mỗi dấu chấm/dấu tiếng Việt đều ép dock co-bung liên tục, đồng thời kích hoạt recompose `EditorContent`!
- **Yêu cầu**:
  - Bỏ cơ chế auto-collapse thanh công cụ theo `ui.drawing` khi đang viết/tẩy.
  - Chỉ thu gọn (compact) thanh công cụ khi người dùng **chủ động bấm vào nút Con trỏ (`Cursor`)** (tham khảo bản cũ: khi mở trang ở trạng thái gọn hoặc đang ở bất kỳ công cụ nào, bấm nút Con trỏ sẽ chuyển sang Con trỏ / toggle thu gọn–mở rộng gọn gàng; khi đang viết thì thanh công cụ đứng yên ổn định).

---

### 5. Giao diện chế độ ngang (Landscape) cần nhỏ hơn nữa + thu gọn nhẹ UI mặc định cho đồng nhất
- **Triệu chứng**: Xoay sang chế độ ngang, thanh trên/thanh dưới và các hộp thoại quá to, chiếm gần hết diện tích viết; UI mặc định cũng hơi to so với tỉ lệ gọn gàng mong muốn.
- **Các vấn đề cụ thể phát hiện trong code**:
  1. **Chrome Editor quá dày khi xoay ngang**: `EditorTopBar` (`56.dp` + status bar) + `ToolDock` (`62.dp` + `dockBottom = 26.dp` + nav bar) ngốn **~200–220dp** trên màn hình điện thoại ngang chỉ cao `360–412dp` (>50% chiều cao!).
  2. **`SelectionBar` hardcode vị trí `112.dp` (`EditorScreen.kt:241`)**: Dù đã kéo dock sang cạnh trái/phải (`dockPos.edge != 0`), `SelectionBar` vẫn lơ lửng cao 112dp ở giữa màn hình ngang!
  3. **Hàng loạt Bottom Sheet bị cắt cụt nút ở chế độ ngang**: `NoteriSheet` (`Sheets.kt:49`) không có `verticalScroll` → `CreateSheet`, `BrushSheet`, `EditorMenu`, `ShapeSheet`, `MindSheet`, `TextEditSheet`, `ExportSheet` đều bị cắt mất các điều khiển dưới cùng (slider cỡ nét, nút Xong khi bật bàn phím, nút Cài đặt nhanh...) trên màn hình ngang!
  4. **Lỗi xoay màn hình bị sai tỉ lệ zoom**: `AndroidManifest.xml:30` khai báo `configChanges` nên `InkSurfaceView` không tạo lại; `InkSurfaceView.onSizeChanged()` (`InkSurfaceView.kt:179-192`) không tính lại `transform.scale` theo `fitScale()` mới khi xoay dọc↔ngang, làm trang giấy bị quá nhỏ hoặc phóng to bất thường.
  5. **Quên safe-area ngang (camera đục lỗ & thanh 3 nút)**: `HomeScreen`, `LargeTitleScaffold`, `LargeTitleGridScaffold`, `EditorTopBar`, `DockPlacement`, `SearchScreen` chỉ pad `statusBars` trên và `navigationBars` dưới, bỏ quên `displayCutoutPadding()` và horizontal `navigationBarsPadding()`.
  6. **Lưới thư viện ở chế độ ngang**: `StaggeredGridCells.Fixed(2)` (`LibraryScreen.kt:80`, `FolderScreen.kt:58`, `SearchScreen.kt:67`) kéo mỗi thẻ trang A4 cao hơn cả chiều cao màn hình ngang. Nên tự tăng số cột theo bề rộng màn hình (adaptive).
- **Góp ý**:
  - Tinh chỉnh bộ token kích thước mặc định (`Dimens.kt`, `EditorTokens.kt`, `FloatingTabBar.kt`) nhỏ gọn hơn một chút (~10–15%) để toàn app nhìn tinh tế, đồng nhất.
  - Tạo cơ chế responsive theo `compactHeight` (điện thoại xoay ngang, ví dụ `screenHeightDp <= 480`): thu nhỏ mạnh `EditorTopBar` (~40–44dp), `ToolDock` (~36–40dp/nút, `dockBottom` gọn sát mép, hoặc mặc định neo cạnh trái/phải ở landscape), biến các popover/sheet thành bố cục cuộn được hoặc 2–3 cột ngang (như bản cũ đã làm rất tốt).

---

### 6. Hiệu năng: App lag, vẽ lag, ZOOM IN VÀO CÀNG LAG HƠN + Tối ưu thông minh & Cài đặt cho máy yếu (KHÔNG giảm chất lượng nét vẽ)
- **Triệu chứng**: Tổng thể app hơi lag, vẽ bị khựng, đặc biệt **càng zoom in vào càng lag nặng**. Người dùng muốn app được tối ưu thông minh cho mọi máy (nhưng **tuyệt đối không hạ chất lượng nét vẽ** vì sẽ rất xấu), và có thêm 1 cài đặt để máy yếu bật lên dùng mượt hơn.
- **6 nguyên nhân gốc rễ cực lớn đã soi ra trong code (đây chính là lý do zoom in bị lag nặng!)**:
  1. **Thủ phạm #1 — `PageLayers` dựng 1 Bitmap nguyên trang khổng lồ (24–48 MB khi zoom in) + vẽ CPU trên Main thread + re-upload toàn bộ texture mỗi nét**:
     - `PageLayers.kt:49-52, 128-132` + `InkSurfaceView.kt:416-420`: thay vì chia ô (tile), cả trang giấy là **1 Bitmap `ARGB_8888` duy nhất** phóng theo bội số `fitScale` (1×..6×), trần tới `12,000,000 px` (**48 MB / trang**, giữ 3 trang `±1` = **144 MB**).
     - Khi zoom 1×, bitmap chỉ ~6 MB. Khi **zoom in 3×–6×**, bitmap phình lên **24–48 MB**.
     - Mỗi lần nhấc bút, `InkSurfaceView.onFinished()` → `PageLayers.append()` (`PageLayers.kt:78-91`) tạo **software `Canvas(bmp)` ngay trên Main thread**, vẽ nét mực ở mật độ zoom 3×–6×, làm đổi HWUI generation ID → buộc GPU **re-upload toàn bộ 24–48 MB texture lên VRAM** sau từng nét/dấu chấm! Viết nhanh 3–4 nét/giây = nghẽn 150–200 MB/s!
     - **Nặng nhất với bút dạ (Highlighter)**: `PageRenderer.drawHighlights()` (`PageRenderer.kt:91-98`) gọi **`canvas.saveLayer(0f, 0f, w, h, lightBlend)` trên toàn bộ bitmap 48 MB** → mỗi nét highlight cấp phát thêm 1 bitmap 48 MB nữa và CPU blend `MULTIPLY` 12 triệu pixel ngay trên Main thread!
  2. **Thủ phạm #2 — Có dù chỉ 1 Note/Chữ/Ảnh trên trang là mất luôn cơ chế `append()` (`InkSurfaceView.kt:338`)**:
     - `if (d.objects(page).isEmpty()) layers.append(...)` → hễ trang có 1 object, mỗi nét vẽ mới kích hoạt **rebuild từ đầu nguyên bitmap 24–48 MB** trên worker thread, ĐỒNG THỜI ép **Main thread** chạy `vector.draw()` vẽ lại toàn bộ trang mỗi frame trong lúc chờ bitmap xong!
  3. **Thủ phạm #3 — Tẩy kích hoạt rebuild 24–48 MB ở tần số 60–120 Hz (`SurfaceEraser.kt:47, 54`)**:
     - Mỗi `ACTION_MOVE` khi tẩy đều tăng `d.version(p)` và gọi `invalidate()` → `drawPage()` gọi `layers.request()` hủy job cũ, clone toàn bộ danh sách nét/object và cấp phát bitmap 24–48 MB mới liên tục ở mỗi khung hình!
  4. **Thủ phạm #4 — Block Main thread vì `@Synchronized StrokeMeshCache.get()` (`StrokeMeshCache.kt:16-25`)**:
     - Cache mesh dùng khóa `@Synchronized` toàn cục chung giữa Main thread và 2 worker thread → khi worker đang tạo JNI mesh trong `synchronized`, Main thread bị kẹt cứng khi `onDraw()` / `append()`.
  5. **Thủ phạm #5 — Không có Viewport Culling & PDF vẽ Highlighter trên Main thread MỖI FRAME**:
     - `PageRenderer` và `ObjectRegistry` duyệt vẽ **100% nét, object, và ~2.400 chấm giấy `DOTS`** dù khi zoom in 4× có tới 90% nằm ngoài màn hình!
     - Với tài liệu PDF/Ảnh (`InkSurfaceView.kt:246-251`), `if (pdf || vectorNow)` chạy `vector.drawHighlights` + `saveLayer` toàn màn hình **trên Main thread ở mọi `onDraw()`** (kể cả lúc pan, zoom, hay di chuyển hover bút!).
     - `InkSurfaceView.onHoverEvent()` (`InkSurfaceView.kt:280-293`) gọi `invalidate()` toàn bộ canvas ở 120–240 Hz khi bút lơ lửng; `PdfBackdrop.update()` (`PdfBackdrop.kt:75-117`) bắn job render tile ngay cả khi đang kéo/zoom chưa dừng + fade animation 120ms gọi `postInvalidateOnAnimation()` liên tục.
  6. **Thủ phạm #6 — Recomposition + reset `InkSurfaceView.config` trên MỖI lần chạm/nhấc bút**:
     - `host.drawing(true/false)` làm recompose `EditorContent` → chạy `AndroidView(update = { v -> v.config = config })` (`EditorScreen.kt:217-220`).
     - Setter `InkSurfaceView.config` (`InkSurfaceView.kt:50-59`) **không kiểm tra `if (field == v) return`** → mỗi lần chạm/nhấc bút đều **xóa `brush = null`** (tạo lại JNI `Brush`), gọi `rebuildOffsets()` và `invalidate()`!
     - Cùng lúc `ToolDock` chạy `AnimatedContent` + `shadow(12.dp)` (`Material.kt:20`) đè lên `InProgressStrokesView` (`SurfaceView`) khiến SurfaceFlinger phải tổng hợp lại lớp liên tục. (Tương tự ở Home, `FloatingTabBar.kt:71-72` đọc `position()` ngay trong composition gây recompose mỗi frame vuốt tab).

- **Góp ý hướng tối ưu thông minh cho MỌI MÁY (giữ 100% chất lượng nét vẽ sắc nét)**:
  - **Chia ô (Tiled Cache 512×512px) hoặc Hardware `RenderNode` theo ô** thay cho 1 bitmap nguyên trang 48 MB:
    - Khi zoom in 4×–6×, trên màn hình chỉ hiển thị vài ô 512×512px (~1 MB/ô thay vì 48 MB/trang!).
    - Khi nhấc bút, chỉ cập nhật/re-record đúng **1–2 ô bị nét mới chạm vào** (dirty-tile update), độ phân giải nét mực vẫn cực sắc nét mà băng thông GPU giảm ~20–40 lần!
    - Dùng **Hardware `RenderNode`** (API 29+, dự án minSdk 28 chỉ cần fallback gọn cho API 28) giúp GPU scale/pan trực tiếp display list mà không tốn CPU rasterize lại khi zoom/pan.
  - **Viewport Culling (Spatial Grid / Bounding Box check)**: Chỉ vẽ những nét mực, object, và vùng chấm/kẻ giấy giao với khung nhìn hiện tại (tính từ ma trận nghịch đảo viewport).
  - **Tách riêng tầng Ink và tầng Objects**: Có sticky note hay ảnh trên trang không bao giờ được làm hỏng tốc độ append nét mực.
  - **Khi đang tẩy (`SurfaceEraser`)**: Tạm hoãn rebuild cache cho tới lúc nhấc tay (`ACTION_UP`) hoặc chỉ đánh dấu dirty các ô bị tẩy.
  - **Bỏ khóa toàn cục ở `StrokeMeshCache`** (chuyển sang `ConcurrentHashMap` / lock theo stroke), giới hạn `saveLayer` của Highlighter vào đúng `bounds` các nét highlight đang thấy thay vì full trang/màn hình, và thêm `if (field == v) return` vào `InkSurfaceView.config`.
  - **Thêm 1 cài đặt thông minh cho máy yếu (ví dụ: `"Chế độ mượt cho máy yếu"` / `"Tối ưu hiệu năng"`) — KHÔNG làm mờ hay xấu nét vẽ**:
    - Gợi ý những gì cài đặt này nên bật/tối ưu mà vẫn giữ nguyên độ sắc nét mực:
      1. Tắt hiệu ứng nặng trên chrome nổi (bỏ `shadow(12.dp)` / crossfade đè lên `SurfaceView`, bỏ fade tile PDF, rút ngắn/tắt transition nặng).
      2. Giảm bộ nhớ đệm đa trang (chỉ giữ cache của trang đang nhìn thay vì `±1` trang xung quanh, giảm áp lực RAM & GC pause trên máy RAM 3–4 GB).
      3. Tạm hoãn toàn bộ tác vụ nền khi đang ở trong Editor (không chạy ML Kit nhận diện chữ, không tạo thumbnail, không refresh widget khi đang viết — chỉ chạy sau khi thoát trang).
      4. Khi đang pan/zoom nhanh thì giữ nguyên lớp hiển thị hiện tại, chỉ re-render tile PDF/mực sau khi dừng tay (~180–200ms); giảm/tắt redraw hover cursor tần số cao.
      5. (Tùy chọn thông minh) Có thể giữ nét chữ mượt nhờ tối ưu pipeline ở trên cho mọi máy, và nút bật chế độ máy yếu giúp cứu ngay những máy chip/RAM yếu bị giật khi dùng nặng.

---

### 7. Bỏ cơ chế/công cụ cuối cùng là "vẽ ra nét thẳng" (`ShapeTool`) vì không cần thiết
- **Triệu chứng**: Người dùng thấy công cụ cuối cùng vẽ ra nét thẳng không cần thiết, muốn bỏ cho gọn.
- **Vị trí trong code**:
  - `feature/editor/tools/ToolRegistry.kt:5-15`: `ShapeTool` (`"Hình"`, mặc định `ShapeMode.LINE` — kéo ra nét thẳng ở `ShapeTool.kt:12, 19`) đang nằm ở **vị trí cuối cùng** (nút thứ 9) trên thanh công cụ dock (bản cũ không có nút này, chỉ có 8 nút).
  - *Lưu ý thêm*: Ngoài `ShapeTool` ở cuối dock, trong app còn có `HoldToShape.kt` (`EditorViewModel.kt:160`, `InkSurfaceView.kt:333`) — cơ chế tự nắn thành nét thẳng/hình khi giữ yên bút 500ms ở cuối nét (đang bật cứng không có công tắc tắt, không có phản hồi trực quan khi giữ, và chạy lên cả Bút dạ).
- **Góp ý**:
  - Bỏ `ShapeTool` khỏi danh sách nút hiển thị trên thanh dock (`ToolRegistry.all`), đẩy vào `hidden` (giống `LassoTool`) để nếu tài liệu cũ đã có hình/mũi tên thì vẫn hiển thị và chỉnh sửa bình thường không crash.
  - Với `HoldToShape`, cân nhắc tắt mặc định hoặc đưa thành 1 công tắc tùy chọn trong Cài đặt (thay vì ép luôn bật không tắt được).

---

### 8. Chạm 2 ngón để Undo: KHÔNG hiện thông báo, cứ undo âm thầm (+ fix bug nhận diện ngón!)
- **Triệu chứng**: Chạm 2 ngón để hoàn tác đang hiện chip thông báo `"Hoàn tác"` ở trên cùng — người dùng muốn bỏ thông báo, cứ undo trực tiếp luôn (như bản cũ chỉ rung nhẹ 1 cái).
- **Nguyên nhân trong code**:
  - `EditorViewModel.kt:200` luôn set `gestureNote = action` (hiện `GestureChip` 700ms ở `EditorScreen.kt:255-257`).
- **Các lỗi ẩn phát hiện cùng chỗ (nên sửa luôn một thể)**:
  1. **Chạm 2 ngón Undo hay bị hụt nếu nhấc ngón 1 trước ngón 2 (`InputRouter.kt:98, 117`)**: `InputRouter` truyền **pointer index** (`ev.actionIndex` / `0 until pointerCount`) thay vì **pointer ID** ổn định vào `MultiTapDetector` (`MultiTapDetector.kt:14-24`). Khi ngón 0 nhấc trước, ngón 1 tụt xuống index 0 và bị so tọa độ với `downX[0], downY[0]` của ngón 0 → vượt ngưỡng `slop` → hủy undo! *(Đáng chú ý: `GesturesPage.kt:146-156` đã fix đúng bằng map `PointerId` trong màn test cử chỉ, nhưng `InputRouter` thì chưa sửa!)*
  2. **Hiện thông báo ngay cả khi không còn gì để Undo/Redo** (`EditorViewModel.kt:187, 200`).
  3. **Chạm 2 ngón Undo không ăn ở chế độ Tẩy** khi `drawWithFinger = true` (`InputRouter.kt:144` chỉ kiểm tra `mode == Mode.GESTURE || mode == Mode.IGNORE`, bỏ sót `Mode.ERASE`).
  4. `GestureChip` và `UndoSnack` (thông báo undo ở trang khác) đang trùng tọa độ `Alignment.TopCenter` và bị nhân đôi `statusBarsPadding()` (vì nằm dưới `EditorTopBar` vốn đã có `statusBarsPadding()`).
- **Yêu cầu**: Tắt `GestureChip` cho Undo/Redo bằng cử chỉ 2/3 ngón (giữ rung haptic nhẹ tinh tế là đủ; chỉ hiện `UndoSnack` khi nhảy/hoàn tác sang trang khác nếu cần) và sửa bug `PointerId` trong `InputRouter`.

---

### 9. Lỗi thoát từ 1 page ra vẫn còn (lúc thoát được lúc không)
- **Triệu chứng**: Đang mở 1 trang bấm quay lại / vuốt thoát có lúc thoát được, có lúc bị kẹt không thoát ra được.
- **5 nguyên nhân gốc rễ gây ra lỗi chập chờn này**:
  1. **Mở trùng 2 màn Editor chồng nhau (`nav/NoteriNavHost.kt:40, 67, 89`)**:
     - `openDoc` gọi `nav.navigate(Route.Editor(it))` **không có `launchSingleTop = true` và không có guard lifecycle/debounce**. Chạm hơi nhanh 2 nhịp (rất dễ dính khi màn chính hơi khựng) sẽ đẩy **2 `Route.Editor(docId)` chồng lên nhau** → bấm Back 1 lần chỉ pop lớp trên và rơi đúng xuống Editor y hệt ở dưới (trông như thoát không ăn!), đồng thời trùng key `"doc-$docId"` làm rối `SharedTransitionLayout`.
  2. **`rememberSystemBack()` dùng `onBackPressedDispatcher` toàn cục (`nav/SystemBack.kt:17-20`)**:
     - Nút `<` trên Editor gọi `onBackPressedDispatcher.onBackPressed()` thay vì pop trực tiếp route hiện tại (`nav.popBackStack()`).
     - Dễ bị chặn/xung đột với `BackHandler` của overlay khác đăng ký sau `NoteriNavHost` (ví dụ `UpdateDialog.kt:49` trong `MainActivity.kt:80`), với `PredictiveBackHandler` đang dở dang, hoặc `FolderScreen.kt:48` gọi `onBack()` từ `LaunchedEffect` khi `FolderHost` đang nằm dưới `EditorHost`!
  3. **`SharedTransitionLayout` (`docBounds`) lệch đích + `SurfaceSnapshot` chạy đồng bộ trên Main thread (`DocTransition.kt:59-76`, `SurfaceSnapshot.kt:50-80`)**:
     - Autosave mỗi 1s cập nhật `updatedAt` trong Room → `LibraryScreen` ở dưới re-sort tài liệu lên vị trí 0 (hoặc ra ngoài vùng cuộn) → khi thoát, shared element không khớp đích (hoặc không có đích nếu mở từ `ReopenRow` / `CreateSheet` / Widget).
     - `SurfaceSnapshot.kt:50-52` đổi visibility của `InProgressStrokesView` (`SurfaceView`) ngay trong `remember {}` và gọi `view.draw(pictureCanvas)` + `Bitmap.createBitmap(picture)` đồng bộ trên UI thread → dễ treo frame đầu khi thoát hoặc làm kẹt trạng thái chuyển cảnh nếu người dùng hủy cử chỉ vuốt back.
  4. **Đóng PDF trên Main thread trong `EditorViewModel.onCleared()` (`EditorViewModel.kt:509`)**:
     - `backdrop?.close(); exportPdf?.close()` chạy ngay trên Main thread; nếu là `AndroidxPdfSource` đang kẹt sandbox service sẽ đóng băng UI lúc thoát.
  5. **Chạm 4 ngón mặc định ẩn luôn thanh trên cùng (`EditorTopBar` + nút Back)** mà không có nút hiện lại rõ ràng (`GestureAction.kt:39`, `EditorViewModel.kt:189`).

---

### 10. Cơ chế nhập PDF siêu lâu và bị treo load mãi không xong
- **Triệu chứng**: Nhập PDF chờ cực lâu, thậm chí đứng mãi không bao giờ load xong.
- **5 nguyên nhân chí mạng trong `feature/pdf/`**:
  1. **TREO VĨNH VIỄN + KHÔNG HỦY ĐƯỢC ở `AndroidxPdfSource.open()` (`AndroidxPdfSource.kt:59-67`)**:
     - `PdfEngines.open()` thử `AndroidxPdfSource` (`androidx.pdf:1.0.0-beta01`) trước và chỉ fallback sang `PlatformPdfSource` nếu có exception.
     - Nhưng `AndroidxPdfSource.open()` gọi `runBlocking { SandboxedPdfLoader(context, Dispatchers.IO).openDocument(Uri.fromFile(file), null) }` **HOÀN TOÀN KHÔNG CÓ `withTimeout`!**
     - Trên nhiều máy/ROM, sandboxed service bị chặn bind hoặc từ chối `file://` URI xuyên process → `openDocument()` treo **vĩnh viễn** không ném lỗi → không bao giờ fallback sang `PlatformPdfSource`!
     - Vì bọc trong `runBlocking`, bấm nút **Hủy** (`job?.cancel()`) cũng **bất lực**, thread IO và service bị treo luôn!
  2. **Duyệt O(N) toàn bộ trang lúc nhập + Mở PDF tới 3 LẦN LIÊN TIẾP (`PdfRepository.kt:46, 119-128`)**:
     - Nhập file → mở PDF → gọi `pageSizes()` đọc kích thước **tất cả N trang tuần tự** (file vài trăm trang đứng im rất lâu ở 100%) → đóng lại → mở Editor mở lại lần 2!
     - Tệ hơn: `PdfRepository.renderCover()` (`PdfRepository.kt:122`) mở PDF **lần 3** và gọi **`src.pageSizes().firstOrNull()` — duyệt sạch TOÀN BỘ N TRANG chỉ để lấy kích thước trang 0!!** Lỗi này còn lặp lại mỗi khi tạo lại thumbnail PDF!
  3. **Đọc SAF cloud bị chặn & bão cập nhật state (`PdfRepository.kt:63-86`, `PdfImportUi.kt:67`)**:
     - `size(uri)` fallback sang `openAssetFileDescriptor()` có thể chặn tải cả file từ Google Drive/OneDrive trước khi hiện thanh tiến trình; `src.read(buf)` không hủy tức thì được; `onProgress` ghi thẳng vào Compose `mutableStateOf` từ `Dispatchers.IO` mỗi 64 KB rồi đứng hình ở `1.0f` lúc `fd.sync()` + mở PDF.
  4. **Không bắt `Throwable`/`Error` (`PdfImportUi.kt:73-75`)**: Chỉ `catch (Exception)` nên nếu dính `OutOfMemoryError` / `UnsatisfiedLinkError` từ thư viện PDF, `ui` kẹt mãi ở trạng thái `Working` không đóng sheet loading.
  5. **`AndroidxPdfSource.close()` race condition (`AndroidxPdfSource.kt:31-55`)**: gọi `doc.close()` trên Main thread trong khi worker tile có thể đang đọc `getPageBitmapSource()`.
- **Góp ý**:
  - Tuyệt đối bỏ `runBlocking`; đặt timeout ngắn (vd 3–4s) hoặc ưu tiên dùng `PlatformPdfSource` (`PdfRenderer` chuẩn Android, mở tức thì trong vài chục ms, cực ổn định, không cần bind sandbox service beta!) làm mặc định, chỉ dùng `androidx.pdf` khi thực sự cần và có fallback an toàn.
  - Tham khảo cách `noteri_old` (`11-pdf.js`): copy xong là lưu DB và mở ngay (chỉ cần đọc tổng số trang + trang đầu tiên để dựng khung, đọc dần kích thước các trang còn lại theo batch nền hoặc lazy). Sửa `renderCover()` chỉ mở đúng trang 0!

---

### 11. Widget: Không kéo full được + Các widget giống nhau, chưa đẹp, chưa thông minh
- **Triệu chứng**:
  1. Kéo thả widget trên màn hình chính điện thoại chỉ kéo được tới một mức cố định nhỏ, không kéo full được.
  2. Các widget nhìn chung chung na ná nhau, chưa có cá tính riêng, chưa thông minh hay đẹp mắt.
- **Nguyên nhân KHÔNG KÉO FULL ĐƯỢC (đã xác nhận 100%)**:
  - **Tất cả 10 file `res/xml/widget_*_info.xml`** đều đặt cứng `android:maxResizeWidth` và `android:maxResizeHeight` rất bé (`150dp–320dp`: Agenda/Week bị khóa tối đa 4×2, Countdown/Folder bị khóa 2×2, Month/Page bị khóa 290dp...) → Launcher Android 12+ khóa cứng không cho kéo full!
  - **Tất cả 10 Glance widget đều dùng `SizeMode.Single`** và **KHÔNG widget nào đọc `LocalSize.current`** → dù bỏ `maxResize*` thì giao diện bên trong vẫn không tự co giãn theo khung mới (như `MiniCalendarWidget.kt:53` hardcode cột trái `96dp` + chữ `40sp`, `CountdownWidget.kt:51` hardcode chữ `34sp`, `FolderWidget.kt:51` thiếu `fillMaxHeight()`).
- **Nguyên nhân CHUNG CHUNG, THIẾU THÔNG MINH & CÁC LỖI TRONG WIDGET**:
  1. **10 preview trong bộ chọn widget giống hệt nhau**: Cả 10 `res/layout/widget_preview_*.xml` đều là 1 hình chữ nhật xám y hệt nhau chỉ có dòng chữ ở giữa!
  2. **Deep link `noteri://today` BỊ CHẾT**: `AgendaWidget`, `CountdownWidget`, `TimetableWidget` đều mở `noteri://today`, nhưng `NoteriNavHost.kt:111-120` **không xử lý `"today"`** và `HomeScreen.kt:55` luôn mở tab `0` (Thư viện) → bấm vào các widget Lịch/Việc làm lại nhảy nhầm về Thư viện!
  3. **Widget không tự cập nhật (stale data)**: `WidgetUpdater.kt:16` quên lắng nghe `timetable` và `dayMarks`; `CalendarViewModel` thêm sự kiện Google Calendar xong không gọi `WidgetRegistry.updateAll`!
  4. **BUG MẤT DỮ LIỆU NGHIÊM TRỌNG (`widget/DayPeekActivity.kt:105`)**: Đổi màu một ngày từ popup widget gọi `setMark(date, ..., mark?.note)` mà **quên truyền `mark?.important`** → tự ghi đè `important = false`, **xóa mất cờ "Ngày quan trọng" và hủy luôn lịch nhắc của ngày đó!**
  5. **Lỗi cấu hình & tính năng chết**:
     - `WeekWidget.kt:74, 87` lấy `WEEK_LABELS = 2`, nhưng `WidgetGrid.kt:24` lại hardcode `maxLabels = 1` (nhãn thứ 2 không bao giờ hiện) và `attention = false`.
     - `MiniCalendarWidget` bật tùy chọn "Nhấp nháy ngày quan trọng" trong config, nhưng `MiniCalendarWidget.Content()` bỏ qua hoàn toàn `cell.heat` và `cell.flag`!
     - `WidgetConfigScreen.kt:76-109`: hiện nhầm mục `"Tuần bắt đầu từ thứ Hai"` cho cả `AGENDA`, `COUNTDOWN`, `TIMETABLE`; lại giấu chỉnh cỡ chữ/màu nhấn của `QUICK` và `FOLDER`; `PageWidget` bấm `+` số trang không có giới hạn trên và đổi sổ không reset `page = 0`.
     - `WidgetTheme.kt:19-30` & `WidgetPalette.kt:26-41`: vẫn đọc hệ màu cũ (`accentIndex`), bỏ qua bảng màu Look mới (P23) & `Tone.Dim` của app → widget nhìn lệch tông, chung chung.
     - `WidgetData.kt:38`: gọi **42 truy vấn ContentResolver liên tiếp (N+1)** mỗi lần vẽ widget Tháng/Mini thay vì dùng `eventsBetween()` đã viết sẵn!
- **Góp ý để nâng tầm từng Widget (đẹp, khác biệt, thông minh)**:
  - Xóa bỏ `android:maxResizeWidth`/`maxResizeHeight` trên toàn bộ 10 XML, chuyển Glance sang `SizeMode.Exact` (hoặc `SizeMode.Responsive`) và dùng `LocalSize.current` để layout tự "nở" thông minh theo kích thước người dùng kéo (từ gọn 1×1/2×2 cho đến full chiều ngang/chiều cao).
  - Tạo preview trực quan riêng trong bộ chọn widget (`widget_preview_*.xml`) và đồng bộ bảng màu với Look/Theme hiện tại của app.
  - Tạo bản sắc rõ ràng cho từng loại widget:
    - **QuickNote**: thay vì mỗi chữ `"+"` trống rỗng → thành thẻ thao tác nhanh đa năng (tùy size: viết nhanh / ghi âm / thêm việc + hiện preview ghi chú nhanh gần nhất).
    - **Agenda**: phân tách rõ Lịch sắp tới vs Việc cần làm / Quá hạn, tăng vùng chạm checkbox (≥40–48dp, hiện chỉ 22dp quá bé), thêm nút `+` thêm nhanh.
    - **Countdown**: thẻ nổi bật với thanh tiến độ/nhấn màu theo độ gấp, cỡ số tự co giãn theo khung widget, kéo rộng ra hiện thêm tên/ngày/giờ.
    - **Timetable**: làm nổi bật tiết đang học & đếm ngược tới tiết kế tiếp, kéo to ra hiện nhiều khung giờ hơn.
    - **Month / Week / Mini**: kéo rộng/cao ra tự động hiện nhiều nhãn sự kiện hơn, hiển thị màu sắc ngày & cờ ngày quan trọng sống động.
    - **Page / Folder**: `PageWidget` render bitmap sắc nét đúng theo tỉ lệ kích thước thực tế khi kéo full; `FolderWidget` giữ đúng dáng túi thư mục có trang lấp ló, tự co giãn theo chiều cao và tôn trọng lựa chọn nền trong suốt/hệ thống.

---

### 12. Thêm tính năng chuyển đổi tài khoản Google Lịch đang kết nối
- **Triệu chứng**: Hiện không thể chọn hoặc chuyển đổi giữa các tài khoản Google Lịch đang đăng nhập trên máy.
- **Nguyên nhân trong code**:
  - `core/data/today/CalendarRepository.kt:17`: `CalendarInfo` chỉ lưu `(id, name, color)`, **không truy vấn `Calendars.ACCOUNT_NAME`, `ACCOUNT_TYPE`, `OWNER_ACCOUNT`, `IS_PRIMARY`**.
  - `eventsBetween()` (`CalendarRepository.kt:29-48`) lấy gộp toàn bộ lịch trên thiết bị không có bộ lọc tài khoản hay danh sách `CALENDAR_ID`.
  - Nếu người dùng có ≥2 tài khoản Google, `AddEventSheet` hiển thị nhiều chip trùng tên `"Events"` / `"Lịch"` không phân biệt được của email nào.
  - Mục `"Kết nối Google Lịch"` trong Cài đặt (`feature/settings/MiscPages.kt:25`) hiện chỉ mở thẳng `PermissionsScreen` (vào rồi không làm gì được nữa!).
- **Yêu cầu & Góp ý**:
  - Đọc đầy đủ `ACCOUNT_NAME`, `ACCOUNT_TYPE`, `CALENDAR_DISPLAY_NAME`, `IS_PRIMARY` từ `CalendarContract.Calendars`.
  - Lưu tài khoản đang chọn / danh sách lịch hiển thị và lịch mặc định để ghi vào `CalendarPrefs`.
  - Cung cấp giao diện **chọn/chuyển tài khoản Google Lịch** (và bật/tắt từng lịch phụ nếu muốn) ngay trong **Cài đặt → Lịch** (thay vì dẫn vào `PermissionsScreen` khi đã có quyền) và có lối chuyển nhanh ngay trên header tab **Lịch**.
  - **Sửa luôn các lỗi Calendar đi kèm**:
    - `DaySheet.kt:70` đang hardcode `canWriteEvents = true` kể cả khi chưa cấp quyền Lịch → chip báo nhầm là "Sự kiện" nhưng lưu ra To-do.
    - `CalendarScreen.kt:148` truyền `canRead()` thay vì `canWrite()` vào `QuickAddBar`; `CalendarScreen.kt:98` chỉ kiểm tra `READ_CALENDAR` mà bỏ qua `WRITE_CALENDAR`.
    - `AddEventSheet.kt:68` không truyền `defaultReminderMin` khi tạo sự kiện và đóng im nếu tạo thất bại.
    - `CalendarRepository.kt:46`: fallback `read(null)` xả cả lịch ẩn & lịch ngày lễ; chưa lọc `STATUS_CANCELED` / sự kiện đã từ chối.

---

### 13. Màn hình Quyền (`PermissionsScreen`) — Đã cho phép hết rồi thì ẩn/đổi nút "Cho phép tất cả"
- **Triệu chứng**: Khi đã cấp đủ tất cả các quyền, nút `"Cho phép tất cả"` vẫn hiện nhưng bấm vào hoàn toàn không có tác dụng (bấm không ăn).
- **Nguyên nhân trong code** (`feature/onboarding/PermissionsScreen.kt:92-112`):
  - Hoàn toàn **không có kiểm tra `allGranted`** cho nút CTA phía dưới (và biến `tick` cũng chưa được đọc ở scope nút dưới nên không tự recompose khi quay về từ Settings).
  - Khi mọi quyền đều `granted == true`, `runtimeToRequest(ctx)` rỗng và `queue` rỗng → hàm `next()` chạy `queue.firstOrNull() ?: return` (chết lặng!). Ngay cả lần mở app đầu tiên, sau khi cấp hết quyền người dùng vẫn buộc phải bấm `"Để sau"` mới vào được app.
- **Lỗi đi kèm trong `PermissionsScreen.kt` nên fix luôn**:
  - Bấm từng dòng quyền lẻ (`line 88`) đang dùng chung `launcher`, nên cấp xong 1 quyền (vd Micro) nó lại tự mở hàng loạt trang Settings của `ExactAlarm` và `Install`!
  - Nếu người dùng lỡ từ chối 2 lần ("Không hỏi lại"), `launcher.launch()` bị Android bỏ qua im lặng — cần fallback mở `ACTION_APPLICATION_DETAILS_SETTINGS`.
  - `ctx.startActivity(intent)` ở dòng 62, 87 thiếu `runCatching` (có thể crash `ActivityNotFoundException` trên 1 số ROM/profile công việc).
- **Yêu cầu**: Khi đã cấp đủ quyền, ẩn nút `"Cho phép tất cả"` (ở màn Cài đặt thì hiện trạng thái gọn `"Đã cấp đủ quyền"`, còn ở lần chạy đầu tiên thì đổi nút chính thành `"Bắt đầu sử dụng"` / `"Tiếp tục"` để vào app).

---

## PHẦN II — CÁC LỖI ẨN NGHIÊM TRỌNG & EDGE CASES TÌM THẤY KHI QA "PHÁ APP"

*(Ngoài 13 mục người dùng nêu ở trên, quá trình kiểm toán code & chạy toàn bộ 365 unit test đã phát hiện thêm các lỗi thật sau — nên xử lý sớm để app thật sự ổn định!)*

### Nhóm A — Crash, ANR & Mất dữ liệu (Nên ưu tiên sửa)
1. **CRASH trên Android 9–12 (API 28–32) khi mở Cài đặt (`SettingsScreen.kt:66`)**:
   - Gọi `PackageManager.PackageInfoFlags.of(0)` (yêu cầu API 33+) trong khi `minSdk = 28` → mở Cài đặt trên máy Android 9–12 sẽ crash ngay với `NoClassDefFoundError`.
2. **Thread-safety Crash/Hỏng đồ họa trong toàn bộ `ObjectRegistry` (`TextObject`, `ImageObject`, `MindNodeObject`, `ArrowObject`, `ShapeObject`, `AudioMarkObject`)**:
   - Các renderer đều là `object` singleton chứa `Paint`, `Path`, `Rect`, `RectF` mutable nhưng bị gọi đồng thời từ Main thread + 2 worker thread của `PageLayers` + worker thumbnail! Đồng thời `InkStroke.bounds` (`core/model/Ink.kt:31`) dùng `LazyThreadSafetyMode.NONE` không an toàn đa luồng.
3. **ANR Main thread khi cài cập nhật APK (`UpdateController.kt:203, 215` → `ApkInstaller.kt:22-33`)**:
   - `ApkInstaller.install()` copy và `fsync` cả file APK (~13 MB) đồng bộ ngay trên **UI thread**.
   - Ngoài ra: `UpdateController.kt:98` bật dialog ngay cả khi chạy `backgroundCheck()` (trái với docstring & bỏ quên `honourSnooze`); `ApkVerifier.kt:16` so sánh `contentHashCode()` 32-bit thay vì so byte/SHA-256; lỗi tải về thất bại im lặng không báo gì; `part.renameTo(target)` dễ fail nếu `target` đã tồn tại.
4. **Sao lưu từng thư mục bị CHẾT HOÀN TOÀN (`feature/library/LibraryOverlays.kt:199-204`)**:
   - Bấm "Xuất" trong menu thư mục chạy `{ state.close(); pick.launch(...) }` → `state.close()` unmount `MenuRows` và hủy đăng ký SAF launcher ngay lập tức → kết quả chọn file bị vứt bỏ, không bao giờ xuất được!
5. **Xuất ảnh PNG / ZIP bị ép thành `.pdf` (`feature/export/ExportSheet.kt:62-63`)**:
   - `CreateDocument(ExportFiles.mime(ext))` chốt cứng MIME `"application/pdf"` từ lần compose đầu tiên; đổi sang PNG hoặc ZIP không cập nhật MIME của contract! Ngoài ra vuốt đóng sheet lúc `busy == true` hủy coroutine giữa chừng, và mở stream `"w"` thay vì `"wt"` dễ dư rác khi ghi đè file lớn hơn.
6. **QuickCapture tạo trùng 2 sổ + 2 thư mục "Ghi nhanh" (`QuickCaptureActivity.kt:37-45`, `CaptureSession.kt:54-58`)**:
   - `finishCapture()` gọi `saveNow()` rồi `finish()`, kích hoạt `onStop()` gọi `saveNow()` lần 2 song song không có `Mutex` → cả 2 cùng thấy `docId == null` nên tạo đúp!
   - Nút **Hoàn tác** trên QuickCapture (`CaptureScreen.kt:89`) bị vô hiệu hóa vĩnh viễn vì `session.canUndo` đọc `ArrayList` thường không phải Compose state.
7. **Ghi âm dễ mất bản thu & rò rỉ micro**:
   - `RecorderSheet.kt:90-98`: đóng sheet lúc đang copy lưu file sẽ hủy `rememberCoroutineScope()` làm mất bản ghi.
   - `HoldToRecord.kt` (`LibraryOverlays.kt:99-116`): đóng `Overlay.Create` (Back/vuốt xuống) khi đang giữ ghi âm làm unmount mà không dừng `container.recorder` → micro chạy ngầm mãi.
   - `PlayerSheet.kt:48, 52` / `AudioPlayer.kt:37`: đọc metadata & `MediaPlayer.prepare()` chạy đồng bộ trên Main thread.
8. **Race condition khi lưu & xóa trang trong Editor (`EditorScreen.kt:225`, `EditorViewModel.kt:229-235, 438-475`)**:
   - `DisposableEffect(view)` giữ closure `onSaveView` cũ từ lần compose đầu → thoát Editor luôn ghi đè `lastPage` bằng trang mở lúc đầu thay vì trang cuối cùng đang xem!
   - `EditorViewModel.save()` phóng nhiều coroutine song song trên `appScope` không tuần tự hóa → bản snapshot cũ có thể ghi đè lên bản mới hơn khi autosave đụng `onPause`/`onCleared`.
   - Xóa trang cuối cùng không clamp `ui.page` → bấm xóa nhanh có thể crash `IndexOutOfBoundsException`. Khi chỉ có 1 trang, `"Xóa sạch trang"` chỉ xóa nét mực mà **bỏ sót toàn bộ Note, Chữ, Ảnh, Mind map**!
9. **Khôi phục sao lưu "Thay thế tất cả" không dọn sạch dữ liệu cũ (`RestoreCommitter.kt:50-90`)**:
   - Không xóa `timetable`, `page_text` (FTS chữ viết tay), `filesDir/thumbs/`, `cacheDir/pdf/` → sót kết quả tìm kiếm & ảnh thu nhỏ ma của sổ đã xóa. Bản sao lưu đầy đủ cũng đang quên xuất bảng `timetable` và phần lớn cài đặt (`AppContainer.kt:51-55`).
   - Nhập `.noteri` bản cũ (`BackupService.kt:62`, `LegacyConverter.kt:96`): giải nén toàn bộ blob 2 lần (rất nặng với file lớn) và ép mọi trang PDF cũ sang khổ dọc `595×842` (méo PDF ngang).

### Nhóm B — Lỗi chức năng & trải nghiệm khó chịu
10. **Tẩy (`SurfaceEraser`) bỏ qua pen offset calibration (`SurfaceEraser.kt:28-55`)**: Người dùng đã chỉnh lệch bút sẽ thấy viết 1 chỗ nhưng tẩy lại ăn lệch sang chỗ khác! Ngoài ra `ACTION_CANCEL` đang gọi `eraser.end()` (chốt xóa luôn thay vì hủy).
11. **Kéo thả sắp xếp ở Thư viện (`DragReorder.kt:59, 126-145`)**:
    - `unregisterPocket()` không bao giờ được gọi → thư mục cuộn khỏi màn hình vẫn giữ `Rect` cũ, kéo ngang vùng trống có thể rơi nhầm vào thư mục vô hình!
    - `pointerInput(grid)` thiếu `rememberUpdatedState` → nhấn giữ các tài liệu vừa mới tạo/nhập **không có tác dụng gì**.
    - Ở màn **Tìm kiếm (`SearchScreen.kt:80, 85`)**, nhấn giữ tài liệu hoặc thư mục đều không mở được menu.
12. **Slider màu thuần (Hue / Strength) tự reset lẫn nhau (`feature/settings/ThemeComponents.kt:88-89, 124, 128`)**: `TrackSlider` dùng `.pointerInput(Unit)` giữ closure cũ → kéo Sắc độ xong kéo Độ đậm sẽ đẩy Sắc độ bật ngược về `220f` ban đầu!
13. **Nhận diện chữ viết tay tiếng Việt bị lỗi nặng (`WritePage.kt:60`, `LineGrouper.kt:18-40`, `MlKitRecognizer.kt:49`)**:
    - Dòng `"Chưa tải được gói, chạm để thử lại"` khi bấm vào lại gọi `setRecognize(false)` (tắt luôn thay vì retry; `retryRecognize` đang là dead code!).
    - `LineGrouper` gom dòng theo độ chồng dọc `> 50%` làm **tách rời toàn bộ dấu thanh/mũ tiếng Việt** (`á, ồ, ạ, ị, i`) thành dòng riêng!
    - Gửi tọa độ trang gốc `(x, y)` vào ML Kit `WritingArea(width, height)` mà chưa trừ offset `(line.left, line.top)`.
14. **Hiệu chỉnh bút (`CalibrateScreen.kt:71, 98, 110-119`)**:
    - `CalibrationSession` phụ thuộc `boardPos` trong `verticalScroll` → chỉ cần cuộn nhẹ 1px (hoặc chữ gợi ý xuống dòng, nhất là ở chế độ ngang) là **mất trắng toàn bộ điểm đang chấm**!
    - Đổi tab Bút ↔ Ngón tay nạp lại giá trị cũ từ lúc mới mở màn hình, bỏ qua giá trị vừa hiệu chỉnh.
15. **Các lỗi vặt quan trọng khác trong Editor**:
    - **`PageStrip` (`PageStrip.kt:88-96`)**: thumbnail danh sách trang không vẽ Objects và không vẽ nền PDF/Ảnh → trang PDF hoặc trang chỉ có Note/Chữ hiện **trắng trơn**!
    - **Khôi phục `ViewState` sai đơn vị (`InkSurfaceView.kt:187`)**: kẹp `transform.scale` (`px/pt`, có thể tới `14+`) vào `MIN_ZOOM..MAX_ZOOM` (`0.5..6.0`) làm lệch zoom/vị trí mỗi khi mở lại trang trên màn hình mật độ điểm ảnh cao.
    - **`ZoomPan` bị giật fling sau khi nhả pinch 2 ngón** (`ZoomPan.kt:48, 102`): không reset `VelocityTracker` khi nhả 1 ngón trong thao tác 2 ngón.
    - **`InkSurfaceView.onDetachedFromWindow()`** hủy `MainScope` vĩnh viễn và quên dọn `settleRunnable`, `hideHover`, `holdTimer`.
    - **`TextEditSheet` + Sticky Note (`ObjectEditing.kt:67-71`)**: bấm Back trên Sticky mới tạo ra 1 sticky rỗng, nhưng xóa chữ của sticky cũ lại xóa bay cả sticky; kéo dãn chữ/mũi tên có thể vượt ngưỡng slider của sheet chỉnh sửa.
    - **Chụp ảnh chèn trang (`ImageDocImport.kt:41`, `EditorScreen.kt:105`)**: lưu `cameraTarget` bằng `remember` thay vì `rememberSaveable` → mất ảnh nếu Activity bị recreate khi chuyển sang app Camera.
    - **Nhân bản nhóm object (`SelectionActions.kt:58`)**: không đổi `meta.group` ID mới → bản sao bị dính chung vào nhóm gốc.
16. **Nhắc nhở & Cài đặt**:
    - `RescheduleReceiver.kt:10` thiếu `goAsync()` (dễ bị hệ thống giết tiến trình trước khi đặt lại báo thức sau reboot) và Manifest thiếu `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` / `ACTION_MY_PACKAGE_REPLACED`.
    - Đổi `"Nhắc trước mặc định"` trong Cài đặt (`SettingsScreen.kt:87`) không gọi `alarms.rescheduleAll()`.
    - Mục cuối cùng trên các trang Cài đặt bị sát/khuất dưới thanh điều hướng 3 nút (`LargeTitleScaffold.kt:65` thiếu `navigationBarsPadding()` + `imePadding()`).
    - `UpdateCapsuleView` (`HomeScreen.kt:98`) đè lên tiêu đề bị thu gọn khi cuộn Thư viện.
    - Vuốt ngang đổi ngày/tuần/tháng trong tab Lịch (`CalendarScreen.kt:139`) dễ tranh chấp cử chỉ với `HorizontalPager` chuyển tab Thư viện ↔ Lịch.
17. **4 Unit Tests đang FAIL khi chạy `./gradlew testDebugUnitTest` (365 tests)**:
    - `DesignRulesTest > noRawDesignValuesOutsideDesignPackage`: lỗi tách đường dẫn Windows (`\`) khiến rule báo sai cả các file bên trong `core\design\`.
    - `PdfImportTest > importCopiesFileAndStoresPageSizes`: lỗi tách tên file chỉ cắt `/` mà không xử lý `\` trên Windows.
    - `P15ImageDocTest > photoEditorDark` & `photoEditorLight`: fail với `AssertionError: photo was never decoded`.

---

## PHẦN III — GÓP Ý TỔNG THỂ VỀ THỨ TỰ ƯU TIÊN

Nếu sắp xếp thành đợt sửa gọn gàng, đề xuất ưu tiên theo tác động thực tế tới người dùng hàng ngày:
1. **Đợt 1 (Sửa gấp trải nghiệm cốt lõi & lỗi nặng)**:
   - Tối ưu kiến trúc vẽ & zoom (`PageLayers` sang tile / `RenderNode`, viewport culling, bỏ auto-collapse `ui.drawing`, sửa setter `config`, sửa `SurfaceEraser` rebuild 120Hz) + thêm nút **Chế độ mượt cho máy yếu**.
   - Sửa treo nhập PDF (`AndroidxPdfSource` timeout / ưu tiên `PlatformPdfSource`, bỏ O(N) trong `import()` & `renderCover()`).
   - Sửa dứt điểm lỗi thoát trang chập chờn (`openDoc` debounce/`launchSingleTop`, `SystemBack` pop trực tiếp, làm sạch `SurfaceSnapshot`/`onCleared`).
   - Sửa kéo 2 ngón pan/zoom hoạt động ở **mọi mode**, bỏ thông báo 2 ngón undo + sửa bug `PointerId`, bỏ nút sao chép ảnh khi bấm note, bỏ `ShapeTool` khỏi dock.
2. **Đợt 2 (UI, Landscape, Quyền, Google Lịch, CreateSheet)**:
   - `CreateSheet` mở full + cuộn được + ăn theo theme của app.
   - Chuẩn hóa kích thước UI gọn hơn một chút + tối ưu mạnh cho **chế độ ngang (Landscape)** (scroll sheet, safe area cutout, scale lại khi xoay màn hình, adaptive grid).
   - Thêm chọn/chuyển đổi **tài khoản Google Lịch** + sửa các bug ghi/đọc lịch.
   - Sửa `PermissionsScreen` ẩn/đổi nút `"Cho phép tất cả"` khi đã cấp đủ quyền + sửa lỗi bấm dòng lẻ & crash Settings API < 33.
3. **Đợt 3 (Làm lại Widget cho đã + dọn các bug ẩn ở Phần II)**:
   - Gỡ khóa `maxResize*` trên cả 10 widget, chuyển `SizeMode.Exact`/`Responsive` đọc `LocalSize.current`, làm đẹp & cá tính hóa từng widget, fix `noteri://today`, fix mất cờ `important` ở `DayPeekActivity`, fix `WidgetUpdater` & N+1 query.
   - Dọn các bug mất dữ liệu/crash ở Phần II (Folder backup, Export MIME, QuickCapture trùng sổ, ObjectRegistry thread-safety, Vietnamese `LineGrouper`, DragReorder, Hue/Strength slider, Calibrate scroll reset, ApkInstaller off-main-thread).
