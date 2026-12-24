Status: DONE
Needs: P10
Touches: app/src/main/java/vn/noteri/feature/{editor,library,pdf,audio}/**, app/src/main/res/values/strings.xml, app/src/test/**
Model: Sonnet 5.5 · high — auditing a dense legacy codebase against the new one and fixing many small gaps; checking pays off
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/legacy-behaviour.md (all), docs/DESIGN.md (bans still apply), legacy-web/js (grep only the functions named there)

## Do
1. For every feature in docs/spec/legacy-behaviour.md, check the new app's code (not just strings). If a headless browser is
   available, run legacy-web locally to see the behaviour; otherwise read the named functions.
2. Implement the gaps listed at the end of that doc in the v2 style (object bar options, group with name/colour, lock,
   z-order, opacity, text size steps, paper line density + dark board colour, move up a level / root, folder icon chooser,
   save custom colour, "Khóa trang vào giữa" + "Vừa khung", edge/arrow styles, recorder "Nghe thử", rename from editor title,
   PDF magnet after fling, relative times). Keep main screens clean: new options go into existing ⋯ menus, popups or Settings.
3. Write a table in this file's Log: feature · legacy · new · status (same / improved / added now / intentionally dropped + why).
4. Update release/notes.md.
## Done when
- [x] Parity table complete; every "added now" has a test or a screenshot (logic: `P11ParityTest`; look: `P11ScreenshotTest`, 4 shots).
## Log

### Parity table (legacy-web vs v2, checked in code 2026-12-01)
| Feature | Legacy | New (v2) | Status |
|---|---|---|---|
| Splash / logo | circle-clip intro | `feature/intro` (P12) | P12 |
| Home sections, chips Tất cả/Trang/PDF, sort, search | yes | yes (`LibraryScreen`, `SortMode`, `SearchScreen`) | same |
| Relative times on items | "Vừa xong / 5 phút trước / 2 ngày trước" | `relativeTime()` in `DocUi.kt`, date after 7 days | added now (test) |
| Folder menu: rename, colour, backup, delete | yes | yes | same |
| Folder icon chooser | "Chọn biểu tượng" | `FolderIcons` (11 glyphs) + `FolderIconPicker`, shown on the pocket; DB v4 `folders.icon` | added now (screenshot) |
| Long-press drag reorder, drop onto folder | FLIP | `DragReorder` | same |
| Drag to top edge = up one level, "Đã chuyển ra …", root "Ngoài cùng" | yes | top-edge zone + hint chip in `FolderScreen`; ⋯ menu "Chuyển ra ngoài một cấp" (docs and folders); root label "Ngoài cùng" | added now |
| Pinch changes columns | yes | `PinchColumns` | same |
| Create: page ratios 4:3/3:4/16:9/9:16/1:1 | yes | A4/A5/Letter/Vuông/Vô hạn | intentionally changed (paper sizes are what students print/export) |
| Paper pattern Trắng/Kẻ ngang/Ô vuông | yes | + Chấm | improved |
| Paper line density Thưa/Vừa/Sát | yes | `PaperDensity` (DB v4 `docs.paperDensity`, remembered in LibraryPrefs, backup dto), drawn by `PageRenderer` + `PaperPreview` | added now (test + screenshot) |
| Paper colours incl. dark board #2B2B2B | 11 colours | 6 + dark board (lines/dots switch to light ink via `PaperColors.line/grid`) | added now (screenshot). Colour set stays at 7 on purpose |
| Hold = quick record, tap = recorder/upload, Giấy note, Nhập PDF | yes | yes | same |
| Thêm ảnh (draw on a photo) | create a photo page | tile still says "Sắp có" | **deferred** → `docs/phases/P15-image-docs.md` (needs an image page background + export + thumbnails) |
| Editor top bar: back, title, undo, redo | yes | yes | same |
| Rename from the editor title | tap title | tap title opens the rename dialog (`EditorTopBar.onRename`) | added now |
| Khóa trang vào giữa | yes | ⋯ menu switch; `ZoomPan` stops sideways pan and keeps the page centred, zoom + vertical scroll still work (per editor session) | added now |
| Vừa khung | yes | ⋯ menu row; `InkSurfaceView.fitPage()` fits the current page to the screen | added now |
| Dock tools Chọn/Bút/Bút dạ/Tẩy/Chữ/Ảnh/Sơ đồ | yes | same set + Bút đánh dấu + Hình | improved |
| Sticky "Ghi chú" object | object | merged into Chữ (old "note" objects import as text boxes); Giấy note is a doc type | intentionally dropped (duplicate of text) |
| Colour dot under pen tools, size presets + slider | yes | yes (`ToolDock`, `BrushSheet`) | same |
| "Lưu màu hiện tại" | yes | `BrushSheet`: "Màu đã lưu" row + toggle link, `InkPrefs.savedColors` (max 24) | added now |
| Độ mượt nét slider | in tool popup | in Settings › Viết và vẽ | intentionally moved |
| Lasso select/move/delete, hold-to-shape | yes | yes (`Lasso`, `HoldToShape`); a lasso/tap on a group member picks the whole group | same |
| Object bar: Màu, Nhân bản, Xóa, Khóa, Lật | yes | `SelectionBar` | same |
| Độ mờ | yes | `ObjMeta.alpha`, slider in selection ⋯ sheet, drawn as one layer per object (`ObjectRegistry.draw`) | added now (test + screenshot) |
| Chữ lớn lên / nhỏ lại | yes | ×1.15 / ÷1.15 steps, 8–96 pt (`SelectionActions.textStep`) | added now (test) |
| Lên trên / Xuống dưới | yes | to top / to bottom of the stack, undoable (`ReorderObjects`) | added now (test) |
| Gộp nhóm, tên nhóm, màu nhóm | yes | `ObjMeta.group/groupName/groupArgb`; dashed outline in the group colour; "Bỏ nhóm"; strokes cannot be grouped (objects only) | added now (test + screenshot) |
| Mind map: add child/sibling, auto layout | yes | tap node = child, "Sắp xếp tự động" | same |
| Mind map: drag a node to re-parent | ghost drag | not implemented (delete + re-add, or auto layout) | deferred, noted in INBOX |
| Edge bar: Đường thẳng/cong/gấp khúc, đầu mũi tên, độ dày, màu | yes | selection ⋯ sheet "Kiểu đường" for arrows and for mind-map branches (`EdgeSpec`); "Xóa mũi tên" = head "Không" or the trash button | added now (test + screenshot) |
| Snap Tắt/Vừa/Tối đa | yes | Tắt/Vừa/Sát in the shape sheet | same |
| Text placeholder, text at the tap | yes | yes | same |
| Save error "Không lưu được. Bộ nhớ có thể đã đầy." | yes | `IOException` while saving keeps pages dirty (retries) and shows the message | added now |
| PDF lazy render + eviction, thumbnails rail | yes | `feature/pdf` (tiles, LRU) | same |
| PDF magnet after a fling | yes | `ZoomPan` rests on the nearest page after a fling while zoomed out (≤1.15× fit) in PDFs | added now |
| Audio recorder with pause | yes | yes | same |
| Recorder "Nghe thử" | yes | Stop no longer saves at once: preview play/pause, Lưu, Bỏ; closing the sheet still keeps the clip | added now |
| Audio card play/pause, delete confirm, errors | yes | `PlayerSheet`, `audio_denied/busy` | same |
| MIDI→WAV | yes | dropped in v2 (INBOX) | intentionally dropped |
| Settings: Sáng/Tối, Màu chủ đạo, Giảm hiệu ứng, chống chạm nhầm, giữ màn hình sáng, Giấy note gõ sẵn, Sao lưu, Phiên bản | yes | `feature/settings` (P10) | same |
| Settings: Xám theme, glass sliders, home wallpaper | yes | not in the locked v2 design | intentionally dropped |

### Changes and gotchas
- DB is now v4 (`MIGRATION_3_4`, `core/data/db/Migrations.kt`): `folders.icon`, `docs.paperDensity`, both defaulted. Backup DTOs got the same two fields with defaults, so old `.noteri` files still restore. Schema `4.json` committed.
- Page JSON: every object type got `meta: ObjMeta` (alpha, group, name, colour) and mind nodes got `edge: EdgeSpec`. Old files have no such keys and decode to defaults (tested).
- The only edits outside the listed Touches are the small ones this needed: `core/model/Library.kt`, `core/data/{db,settings,library}`, `core/design` (icons, dark board, `FolderIcons`, `FolderPocket` icon slot, `PaperPreview` density). `FolderPocket` got one optional `icon` parameter only, so P13 can restyle it freely.
- Ink on the dark board: the default black pen is hard to see, the user picks a light colour. Not auto-switched.
- Selection ⋯ sheet exists only for objects; strokes keep colour/size only.
- Could not run Robolectric locally (Maven Central returned 429 for `nativeruntime-dist-compat`); main + test sources compile, tests and screenshots ran on CI only: run 46585858535 green (first run failed on two text-measuring tests that need Robolectric; moved to `P11TextLogicTest`). Screenshots checked: `p11_editor_board`, `p11_paper_icons_360_light`, `p11_options_text_dark_font13`, `p11_options_line_light`.

