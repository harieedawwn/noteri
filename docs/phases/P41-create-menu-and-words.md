Status: DONE
Needs: P40
Touches: feature/library/Create*, core/design/CreateDims.kt, res/values/strings*.xml
Model: Sonnet 5.6 · medium — picture is locked, wording is a merge, tests prove it
Chain: no
Deploy: yes
Read: docs/spec/v6/create.md

# P41 · Create menu with character, one voice for all words

The user picked the coloured tiles and asked for them to look expensive: rendered 3D objects, rich colour. The look is locked in `docs/ref/v6-create-menu.jpg`
(left: Dịu and Tối, right: Sáng). The rewritten words are in `docs/ref/words.txt`.

## Goal
He called the current create menu tidy but without any style. Rebuild it to the picked picture. And every word in the app reads calm, clear and consistent.

## Fixed
- Seven kinds, all equal in rank: Trang, Note, Ghi âm, PDF (two per row), Ảnh, Văn bản, Thư mục (three in the last row). Names only, no captions, no "Viết ngay / Chọn giấy" pair.
- Icons are ready: `res/drawable-nodpi/create3d_*.webp` (448 px, transparent; source `assets-src/create3d/icons.py`). Do not redraw them as vectors.
  Decode them once off the main thread at the shown size, before the menu can open, so the sheet never pops in empty.
- Tile numbers (dp). Wide tile: height 122, radius 24, name left 16 centred, 20 sp w650; icon 122 at the right, 3 above the top (Ghi âm: 104, 4 past the right edge of the tile box, 9 down; its name keeps at least 10 clear of the icon).
  Small tile: height 150, icon 118 centred at the top, name 18 sp at the bottom. Gap 12, sheet padding 16.
- Tile fill: radial gradient centred at 82 % / 62 %, dark themes `centre → edge` with a 1 dp light top hairline, light theme `centre → edge` with the name in the dark edge colour.
  | | dark centre | dark edge | light centre | light edge |
  |---|---|---|---|---|
  | Trang | #C9583A | #7A2A1E | #FFC3A2 | #FFE6D8 |
  | Note | #C98A2B | #7A4A12 | #FFDD8C | #FFF1CC |
  | Ghi âm | #3A7FD0 | #173B78 | #A9D8FF | #DDF1FF |
  | PDF | #BE3A3C | #6E1722 | #FFB6AC | #FFE1DC |
  | Ảnh | #1F938F | #0C4A55 | #9BE6D8 | #D8F7F0 |
  | Văn bản | #6B56CC | #33256F | #C5B6FF | #E9E3FF |
  | Thư mục | #4C9447 | #1B4F33 | #BFE598 | #E6F6D2 |
- Soft drop shadow under each icon in the tile's edge colour, prerendered or cached, not blurred per frame. On press the icon scales to about .94 and springs back; on open the
  icons rise a few dp one after another (`Motion.kt`, off with "Giảm chuyển động"). Record these gradients in `docs/DESIGN.md` as allowed.
- "Trang" opens the paper setup with the last paper already chosen. Holding Ghi âm still records at once.
- Names everywhere: "Trang vở" → "Trang"; "Ghi nhanh" and "Giấy note" → "Note" (library, filter, widgets, tile, shortcuts, sticky tool, settings search).
- `docs/ref/words.txt` has lines `key = text`; `key#n` or `key#other` = array or plural entry. Only listed keys change. A line that loses a placeholder
  (`%1$s`…) is skipped and named in the Log. Old words stay findable in `SettingsIndex`.
- `capture_folder` renames a folder that may already exist on the phone: existing notes stay reachable and no second folder appears (test it).
- If the words are longer than their place, fix the wording, not the type size.

## Done when
- [x] Contact sheet beside the reference: menu in Sáng, Dịu, Tối, landscape, tablet, font 1.3
- [x] Script check: every key still exists and placeholders match the old text
- [x] No "Trang vở", "Ghi nhanh", "Giấy note" left in `res/values`; captions of the menu and other unused strings removed
- [x] CI green, `release/notes.md` rewritten

## Not now
- New features

## Log
- Đã làm: menu 7 ô theo ảnh chốt (`CreateSheet.kt`, `CreateKind.kt`, `CreateIcons.kt`; bỏ `CreateArt.kt`), 109 chữ từ `words.txt`, bỏ 14 chuỗi thừa,
  thư mục "Ghi nhanh" cũ được đổi tên thành "Note" (không tạo thư mục thứ hai).
- Đã kiểm tra: ảnh `p41_*` (Sáng, Dịu, Tối, ngang, tablet, font 1.3, máy hẹp) cạnh ảnh mẫu; script khóa và placeholder (không lệch); unit test.
- Giả định: tờ menu bỏ tiêu đề như ảnh mẫu; máy ngang xếp 4 + 3 ô đứng thấp; máy hẹp / chữ to thì 4 hình lớn cùng thu nhỏ.
  Khóa `text_hint` trong `words.txt` không còn trong app nên bỏ qua. Không dòng nào mất placeholder.
- Chưa thử trên máy thật: chuyển động nhấn / nổi lên, giữ Ghi âm.
- CI xanh (run 52894535154); lần đầu đỏ vì một test còn tìm chữ "Nhắc tôi". APK và `update.json` đã đăng.
