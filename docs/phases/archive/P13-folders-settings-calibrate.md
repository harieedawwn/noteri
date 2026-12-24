Status: DONE
Needs: P11, P12
Touches: app/src/main/java/vn/noteri/core/design/components/FolderPocket.kt, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/feature/settings/**, app/src/main/java/vn/noteri/feature/calibrate/**, app/src/main/java/vn/noteri/feature/editor/input/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · high — three user-reported UX problems; previews fix the look, but state/flow details need care
Chain: no
Deploy: yes · Screenshots: ≤6
Read: preview canvas page "Giao diện app", row "Sửa theo góp ý 1/12" (artboards Folders, Settings, SettingsWrite, CalibrateV2); docs/DESIGN.md

## User feedback (2026-12-01)
- Folders look broken. The old app had a dark "window" showing whether a folder contains subfolders, plus file previews,
  but its folder art did not read as a folder. Wants both signals, in a folder that clearly looks like a folder.
- Settings is messy and hard to use: needs priority order and clearer, more direct controls.
- Pen offset calibration feels "mid": after leaving the screen they can't tell whether it was applied.

## Do
1. FolderPocket v3 (artboard Folders): back panel + tab; up to 2 subfolders shown as small folder shapes in their own colours
   standing at the back-left; up to 2 newest page thumbnails (real render) peeking in front of them; front flap with a light
   lip strip at its top edge, name + meta "2 thư mục, 12 trang" / "Chưa có gì". Works in shelf (148dp) and grid. First find
   and fix whatever renders wrong in the current pocket (clipping, z-order, sizes, thumbnails not loading); note the cause in Log.
2. Settings (artboards Settings, SettingsWrite): root = large title, visual theme picker (3 mini previews Sáng/Tối/Tự động),
   then 3 groups of navigation rows with coloured icon tiles and a one-line live summary of current values:
   [Viết và vẽ, Giao diện, Thư viện] [Hôm nay và nhắc việc, Widget] [Sao lưu và khôi phục, Ứng dụng]. Each sub-screen:
   controls show their effect (live stroke preview for "Độ mượt nét"; segmented controls instead of cycling rows; switches
   with a one-line explanation only where the name isn't enough). Order inside Viết và vẽ: smoothing preview, Hiệu chỉnh bút
   card (status chip), palm rejection, finger drawing, keep screen on, snap level. Giao diện: theme, accent, "Âm thanh giao diện",
   "Giảm hiệu ứng". Icons must match meaning (no lasso for palm, no lock for screen-on).
3. Calibration v2 (artboard CalibrateV2): steps bar (Chạm 5 điểm → Chỉnh tinh → Viết thử); every change is saved immediately
   and shows a "Đã lưu" chip; the test pad draws both the raw touch path (grey dotted) and the corrected stroke (blue) so the
   effect is visible; d-pad 0.5px steps with long-press repeat; "Đặt lại về 0"; "Đo lại"; "Xong" exits and shows a snackbar
   "Đã áp dụng độ lệch cho bút". Settings row and editor ⋯ menu show the live status ("Đang bật: ngang +3,5 px, dọc −6,0 px"
   or "Chưa hiệu chỉnh"). Verify end-to-end that the editor reads the saved offset immediately (no restart): add a test.
4. Update release/notes.md.
## Done when
- [x] Screenshots match the four artboards (light + dark); folder states: subfolders+pages, pages only, subfolders only, empty.
- [x] Test: saving an offset in Calibrate changes the editor's input transform without restarting.
## Log
- Folder bug causes: (1) pocket received only `Paper` so peeks were blank paper, never the real render (ink/PDF) — now FolderCell passes the newest docs through `LocalThumbnails`; (2) no signal for subfolders; (3) back panel had a rounded top-left corner that left a notch under the tab (user report; now square there) and the lip strip did not follow the flap corners (now drawn inside the flap); pages were sized from the page aspect so tall pages poked over the tab — now fixed-size cropped boxes. Pocket API changed: `FolderPocket(name, meta, colorIndex, subColors, peekCount, ..., peek = { i, m -> })`; library code uses `FolderCell(FolderUi)`.
- Settings: root + `SettingsPage` sub-screens (state in SettingsScreen, Back leaves sub-page first). New: `snap` pref in InkPrefs (EditorViewModel seeds from it and saves changes), `StatusColors`, `SettingsTiles`, `SettingsDims`, icons Crosshair/Moon/Grid4/Download/Info (core/design, small additive edits outside Touches).
- Calibration: autosave (120 ms debounce, flushed on Xong/back, written on appScope). Status uses the window centre as reference everywhere (`CalibrationStatus`, `penStatusText`); editor ⋯ menu got `calibrationStatus`. "Đã áp dụng độ lệch cho bút" snackbar shows inside the calibrate screen for 0.9 s before leaving (no cross-screen snackbar host exists).
- Tests: P13LogicTest (status, smoothing, offset flow -> InkInput matrix, nudge+Xong saves, FolderUi), P13ScreenshotTest (6 shots). Known: at font scale 1.3 long meta ("2 thư mục, 12 trang") ellipsizes on the pocket.
