# Noteri design v2 (locked 2026-12-01) + v3 changes (2026-12-02)

## v3 changes (override anything below that disagrees)
- Tabs are "Thư viện" and "Lịch" (the Hôm nay page is replaced by the calendar, docs/spec/v3/calendar.md).
- Editor dock (any edge or floating, moved by its grip): Con trỏ, favourite pens, Tẩy, Chữ, Ảnh, Giấy note, Sơ đồ tư duy. No "Bút dạ". New pages open in cursor
  mode with the compact dock. Popups use theme ink colours (never hardcoded black).
- Settings home is a live bento of tiles (docs/spec/v3/settings-themes.md, artboard SettingsV3); no phone-style list.
- Modes: Sáng, Dịu, Tối, Theo máy; 12 unnamed palettes + a pure-hue slider; behind them an ink wash (docs/spec/v6/look.md).
- Highlighter composites over everything on the page (multiply on light, screen on dark) and under pen ink.
- Library on phones: 2 columns by default; titles up to 2 lines; untitled pages show a date-time title.
- Launcher icon art ≈ 58% of the tile (scale 0.92). Intro and transitions: docs/spec/v3/motion.md.
- Preview canvas page "v3: nâng cấp toàn diện" is the visual reference for all of the above.

Preview: https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy — artboards Main (Thư viện ↔ Hôm nay ↔ editor),
Widgets, WidgetConfig, Update, Calibrate. Match them; when this file and the preview disagree, this file wins.
Code tokens: `app/src/main/java/vn/noteri/core/design/`.

## Direction: "expensive and quiet", in the spirit of Apple Music
The user's words: giống app xịn như Apple Music, nhìn expensive, gọn, bỏ phần không cần thiết vào cài đặt.
- Content is the hero: real page previews (the user's own handwriting), folder pockets showing the pages inside.
  Chrome is minimal: one large title per screen, one gear button, one floating tab bar, one floating "+".
- Large bold titles (34sp, 800, −0.025em) that collapse into a small centred title when scrolled (Apple style).
- Sections are horizontal shelves or grids under a 21sp bold heading with a chevron ("Thư mục ›" opens all folders).
- Colour comes from content (paper colours, folder colours, ink). UI chrome stays neutral; ink blue accent only for
  the selected tab, primary actions and today's date.
- Floating chrome (tab bar, "+", editor tool dock, update dialog, sheets' handles) uses a translucent material:
  RenderEffect blur 28dp + 74% surface tint on Android 12+; opaque surface2 fallback below 12 or with
  "Giảm hiệu ứng". Blur is ONLY on floating chrome, never on content or cards.

## Screens
- Home = HorizontalPager(Thư viện, Hôm nay). Floating tab bar bottom-left (2 tabs, icon + label, selected capsule
  slides with the pager offset continuously), floating circular "+" bottom-right. Swipe anywhere to switch.
- Thư viện: gear (top right) → large title → search field (tap opens search screen) → "Thư mục ›" horizontal shelf of
  FolderPocket → "Gần đây" heading with filter chips (Tất cả / Trang / PDF / Giấy note) → 2-column staggered grid
  of PageThumb. Nothing else: sort, view options, theme, backup, calibration all live in Settings or the ⋯ menus.
- FolderPocket (148dp wide): back panel (darker shade) with a tab, two real page thumbnails of its newest docs peeking
  out tilted −6° / +5°, front pocket (folder colour) with name (16sp bold, 1 line) + count. No icon badges.
- PageThumb: the doc's first (or last opened) page rendered with its real paper colour/pattern and ink, radius 12, soft
  shadow, height follows the page aspect (staggered grid). Title 15sp semibold 1 line + date/page count, ⋯ button.
  PDF: small black "PDF" tag bottom-left. No coloured pills, no folded corners.
- Hôm nay: gear → large title "Hôm nay" + date line → week strip (days the user coloured show that colour; today
  accent) → cards (Lịch, Ghi nhanh, Đếm ngược, Việc cần làm…), radius 20, no tape, no rotation.
- Editor: content edge to edge; top bar = back, title, page counter; floating material tool dock, at the bottom until the user moves it.
- Settings: grouped list like iOS Settings (rows with a leading tinted icon tile, chevron), sections:
  Giao diện, Viết và vẽ, Hôm nay và thông báo, Widget, Sao lưu, Ứng dụng (cập nhật, phiên bản, quyền).

## Tokens
Light: bg #F7F5F0 · surface #FFFFFF · surface2 #EDEAE4 · ink #16181D · ink2 #60646D (was #6B6F78: 4.2:1 on surface2, P23 contrast test) · line ink@8% ·
accent #243BB2 (SignatureBlue) / on #FFFFFF · material rgba(255,255,255,.74) · danger #B93B28 (was #C2412D: 4.3:1 on surface2).
Dark (first-class, Apple Music-like): bg #0D0E11 · surface #17191E · surface2 #22242A · ink #F2F0EC · ink2 #9A9DA6 ·
line white@8% · accent #8EA4FF / on #0E1430 · material rgba(30,32,38,.72). Dark: no shadows; page thumbnails keep
their paper colours (pages are paper, not UI).
Paper colours: Trắng #FFFFFF · Kem #FBF3DC · Hồng #FBE3DA · Xanh #E3ECF8 · Bạc hà #E2F1E6 · Vàng #FFF4C2.
Patterns: Trơn, Kẻ ngang (line every 8mm), Ô vuông (5mm), Chấm. Pattern ink = #2F4FD0 @16% (lines), #16181D @9% (grid).
Folder colours (front / back): Cam đất #C8643F/#9A4A2C · Xanh két #3E8E8A/#2B6A67 · Tím #6B5BB5/#4E4291 ·
Ô liu #7C9A4A/#5F7234 · Nâu #8A5A3C/#6A4329 · Cát #C49A55/#9C7838 · Than #4A5568/#323A48 · Hồng #C2577A/#97405D.
Day colours (calendar marks): the 8 folder fronts + soft tints #E8B4B8, #D9CCF2, #CDE6D3, #F6DFA4.
Ink defaults: #1E2433 · #24389C · #C2412D · #2E7D5B · #7A4BC2 · highlighter #FFD640 @55% multiply.
Type: Google Sans Flex (variable). largeTitle 34/800/−0.025em · title 21/700/−0.015em · headline 17/600 ·
body 15/400 · label 13/500 · caption 12/400 · tab 11/600 · bigNumber 46–56/800/−0.03em tabular.
Spacing 4·8·12·14·16·20·24·32. Screen padding 20. Radius: card 20, page thumb 12, folder 18, widget 24–28 (user
adjustable), tab bar/“+” fully round (they are floating capsules), buttons 14, chips 16 (pill ok for chips).
Shadow (light only): 0 1 2 ink@6% + 0 8 24 ink@8%. Targets ≥ 44dp.
Icons: one family (Lucide-like), 24dp grid, 1.8–1.9 stroke, round caps; ImageVectors in core/design/Icons.kt.

## Motion
Spring-first, interruptible. Opening a page: shared-element container transform from PageThumb to the editor page
(400ms emphasized), predictive back reverses it under the finger. Tab capsule follows the pager offset. Large title
collapses with scroll (no animation of its own). Sheets: spring, no overshoot. Press scale 0.97.
Curves/durations: Motion.kt. Reduced motion → crossfades only.

## Bans
Eyebrow/ALL-CAPS section labels (the old "THƯ MỤC", "TỆP"), coloured pill badges on thumbnails ("Note"), folded corners,
washi tape, rotated cards in the UI (tilt only for pages peeking from a folder), gradients except the "Tạo mới" tiles (radial light on each tile,
`core/design/CreateDims.kt`), the widget/update
hero art and paper patterns, emoji, hint boxes, filler copy. Every extra button on a main screen needs a reason.

## Copy
Thư viện · Hôm nay · Tạo mới · Trang mới · Nhập PDF · Note · Thư mục mới · Ghi âm · Gần đây · Thư mục ·
Tìm trong ghi chú · Cài đặt · Có bản cập nhật · Cập nhật ngay · Để sau · Có gì mới · Hiệu chỉnh bút ·
Kết nối Google Lịch · Đếm ngược · Việc cần làm · Độ đục nền · Viền · Bo góc · Chạm để xem lớn.
Errors: what happened + what to do, no apology.
