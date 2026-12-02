# P23 settings v3 + themes — artboards SettingsV3, Gestures, Palettes

User: settings looked like phone settings, confusing and ugly; wants something creative and unique but easy.

## Settings home = "bàn điều khiển sống" (live bento)
Large title "Cài đặt", round back + search buttons. A 2-column bento of LIVE tiles, ordered by use:
1. Giao diện (tall): a mini Noteri screen drawn with the current palette + segmented Sáng/Dịu/Tối right on the tile
   (changes instantly with a circular reveal from the tap point).
2. Viết và vẽ: a sample stroke drawn with the user's current pen/smoothing + chip "Độ lệch đang bật/chưa chỉnh".
3. Cử chỉ: finger dots + current 2-finger action.
4. Lịch và nhắc việc (wide): this week's 7 days with their day colours + "Google Lịch đã nối, nhắc trước 10 phút".
5. Âm thanh: waveform + an on/off switch directly on the tile (no sub-page needed for the common action).
6. Widget: stacked mini widgets + "3 đang đặt".
7. Sao lưu: ring + "Tự động mỗi tuần, lần cuối hôm qua".
8. Ứng dụng: app icon + "Mới nhất" / "Có bản mới" badge, version, permissions.
Tap a tile → it expands into its page (shared-bounds container transform, the tile's preview becomes the page header
and stays live while you change controls below). Search: type a word → matching rows from all pages, tap → jumps there
with a brief highlight. Each sub-page: preview on top, then 2–6 controls max; advanced items under "Thêm".
Controls show effect, not descriptions (segmented controls, sliders with live preview, switches with one short line only
when the name is not enough). Icons match meaning (no lasso for palm, no lock for screen-on).

## Themes
Modes: Sáng, Dịu (soft grey for people who like neither light nor dark: bg ≈ L 25%, surfaces L 30–34%, text L 92%),
Tối, Theo máy. 12 palettes shown as mini screenshots WITHOUT names (user request). Each palette = accent + tinted bg +
a light "bonus": desk pattern (dots, faint grid, linen, diagonal hatch, wave lines, soft light from top), at ≤ 8% contrast,
never behind text blocks. "Màu thuần": hue slider (rainbow track like the old app) + "Độ đậm của sắc trên nền" slider,
no bonus. All palettes must pass contrast 4.5:1 for text in all three modes (unit test over all combos).
Widgets follow the app palette when their theme is "Theo ứng dụng". Supersedes P16.

## Gestures page (Gestures artboard)
Test pad at top ("Chạm thử bằng nhiều ngón") shows the recognised gesture → action. Rows: Chạm 2/3/4 ngón,
Chạm đúp 2/3 ngón, each with an animated finger-dot glyph (plays 2 cycles when the row opens, no idle loop) and the
action chip; tapping the row expands the action chips inline (no dialogs). "Đặt lại mặc định" at the end.
