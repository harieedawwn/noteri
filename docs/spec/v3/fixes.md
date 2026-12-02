# P17 fixes — root causes found by the manager (2026-12-02)

1. **Undo moves the camera** (user: "undo khi zoom sâu thì di cam đi chỗ khác"). `feature/editor/EditorViewModel.kt`
   `undo()/redo()` set `changed(scrollTo = page)` and `EditorScreen` reacts with `scrollToPage()`, which resets zoom/offset.
   Fix: undo/redo NEVER moves, zooms or scrolls the view. If the affected content is entirely off-screen, show a small
   chip "Đã hoàn tác ở trang 3" with "Xem" (tap = animate there). Test: undo at zoom 4× keeps the transform identical.
2. **Calibration trail line**. `feature/calibrate/CalibrateParts.kt` builds one Path from ALL raw points of all strokes
   (`moveTo` once, then `lineTo` for every point) so a line joins the previous stroke to the next. Store strokes as a
   list of point lists; `moveTo` at each stroke start. Same for the corrected path.
   Also: first tab = "Ngón tay", second = "Bút cảm ứng" (finger is the default). Under the tabs show a live detector
   chip: "Đang nhận: ngón tay" / "Đang nhận: bút cảm ứng" from MotionEvent.getToolType, so users with a passive rubber-tip
   pen (reports as finger) understand which profile applies. Subtitle under the finger tab: "Gồm cả bút đầu cao su".
3. **UI sounds inaudible**. `core/sound/UiSound.kt` uses USAGE_ASSISTANCE_SONIFICATION (follows ring/notification volume)
   AND skips playback when the ringer is not NORMAL — the user's phone is on silent, so nothing ever plays. Fix:
   AudioAttributes USAGE_GAME + CONTENT_TYPE_SONIFICATION (follows media volume, what the user turns up), ignore ringer
   mode by default; add setting "Im khi máy để im lặng" (default off). Keep the 50ms rate limit and the master switch.
4. **Remove "Bút dạ" (marker)**: delete tools/MarkerTool.kt + registry line + InkTool.MARKER usage in new strokes
   (keep rendering existing marker strokes as pen so old notes still show). Dock order (v3): Con trỏ, Bút,
   Bút đánh dấu, Tẩy, Chữ, Ảnh, Giấy note, Sơ đồ tư duy (cursor + mind map tools arrive in P20; leave slots).
5. **Size dots stay black in dark mode** (brush popup): draw preset dots and the preview stroke with
   NoteriTheme.colors.ink, never Color.Black. Grep the editor UI for hardcoded black.
6. **Mic button while viewing an imported page/PDF**: remove `RecordMarkBar` from the editor entirely (recording lives in
   the create sheet, see recorder.md). Keep AudioMark playback for old data.
7. **Icon too big**: adaptive foreground art scale 1.22 → 0.92 around (256,262) (art ≈ 58% of the tile; see IntroV3
   artboard "Trước/Sau"). Regenerate monochrome layer with the same scale.
8. **Names truncated** ("Trang k…", "16 phút trước · 1 tra…"): phones default to 2 columns (3 only by pinch, and only
   ≥ 600dp wide by default). PageThumb title: up to 2 lines, `TextOverflow.Ellipsis` only after line 2, hyphen-free
   word wrap; meta on ONE line with a short form: "16 phút", "5 giờ", "Hôm qua", "21/10" + page count only if > 1
   ("· 3 trang" is two items, allowed). Untitled pages: never show "Trang không tên"; show the date-time title
   "Ghi chú 2/12, 14:39" until P25 gives handwriting titles. Folder pockets: name up to 2 lines.
9. **"Lịch hôm nay" card with edit arrows overlapping** (screenshot 2): remove the card edit mode (arrows/⋮/× overlay)
   now; the Hôm nay tab is replaced by the Lịch tab in P19. Rename the tab label to "Lịch" now.
10. **Update check must be silent**: on app start (and at most every 6h, plus a WorkManager daily check when charging
   on unmetered network) fetch update.json in the background. If newer: download silently on unmetered network,
   then show a small capsule on the Library header "Bản mới đã sẵn sàng" (tap → the existing dialog in its "Cài ngay"
   state). On metered network the capsule says "Có bản mới" and tapping downloads. Never pop the dialog by itself,
   never while the editor is open. Gear tile in Settings shows a dot.
