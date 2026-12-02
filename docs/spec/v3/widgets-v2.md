# P22 widgets v2 — artboards WidgetsV3, WidgetsV3b (better than the reference app the user showed)

Widgets (Glance, one file each + registry): Tháng (4×4, the hero), Tuần (4×2), Lịch nhỏ (4×2: big date + mini month),
Đếm ngược (2×2 list, coloured number pills), Việc hôm nay (2×2, check without opening), Thời khoá biểu (4×2),
Trang (2×2…4×4, existing), Ghi nhanh (2×2: sticky look; tap = quick-ink popup, see smart.md), Thư mục (existing).

## Month widget content
Header "Tháng 12" + year, ‹ › (ActionCallback, no app launch). Ticker line under the header rotating up to 3 items:
"Còn 12 ngày: Kiểm tra Lý", "Hôm nay 19:30: Học bài Sử" — implemented with `AndroidRemoteViews` wrapping a
ViewFlipper (autoStart, flipInterval 4000ms, slide-up in/out animations) because Glance has no animation API.
Cells: soft day-colour fill, day number, 1–2 tiny chips (events/tasks/day note), done = strikethrough, today = accent
circle, out-of-month days 30% opacity. Cell tap = day peek popup (translucent activity, not the full app).

## Attention ("làm sao để mình chú ý ngày đó")
Important days (DayMark.important or events tagged "quan trọng"):
- heat: colour intensity rises as the day approaches (≥14 days: soft tint; 7: medium; ≤3: full colour + white text);
- ≤ 3 days away: the cell gets a ring and a gentle "pulse" — a ViewFlipper alternating two frames of that cell
  (ring / ring + halo) every 1.5s while the widget is visible; the ticker shows it first;
- on the day: cell fully coloured + flag icon; the widget header ticker is pinned to it.
Users can turn attention off per widget (style sheet: "Nhấp nháy ngày quan trọng").
Battery: no periodic updates faster than 30 min; flipper animation runs inside the launcher process, cheap.

## Style per widget (existing WidgetConfig)
Add for calendar widgets: theme (Sáng/Tối/Theo máy/Trong suốt), corner radius, opacity, show week numbers,
week start, text size, accent colour. Live preview on top (as now).
