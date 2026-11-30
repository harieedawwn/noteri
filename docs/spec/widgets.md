# Home-screen widgets (Glance) — user wants many, pretty, and individually adjustable

Preview artboards: Widgets, WidgetConfig. Package `widget/`: one file per widget type + `WidgetRegistry.kt`;
shared `WidgetStyle` + config screen.

## Types
| Widget | Sizes | Content |
|---|---|---|
| Trang ghi chú (Page) | 2x2 … 4x4, resizable | one chosen page rendered as a bitmap (real ink, paper colour/pattern) |
| Giấy note (Sticky) | 2x2, 3x2 | a NOTE doc's text/ink |
| Tháng (Month) | 4x4, 4x3 | month grid, per-day colour, up to 1–2 short event/task labels per cell, today ring, ‹ › month buttons |
| Tuần (Week) | 4x2 | 7 columns, day colour, top item per day + colour bar |
| Hôm nay (Agenda) | 4x2, 2x2 | next events + to-dos with check buttons (toggle without opening the app) |
| Đếm ngược | 1x1, 2x2 | days to a chosen countdown |
| Thư mục | 2x2 | a folder pocket; tap opens the folder |

## Per-widget style (WidgetConfig activity, opened on add and by long-press → "Chỉnh widget")
Content picker (which page/note/folder/countdown), Độ đục nền 0–100%, Viền Không/Mảnh/Đậm + colour (white 60%,
accent, any folder colour, black), Bo góc 0–36dp, Nền Giấy / Trong suốt / Tối / Theo hệ thống, Cỡ chữ (calendar
widgets), Màu nhấn (calendar), "Chạm để xem lớn" (page/sticky). Live preview on top over a blurred copy of the
home wallpaper (WallpaperManager peek if permitted, else a neutral gradient). Saved per appWidgetId in DataStore.

## Tap behaviour
- Page / Sticky with "Chạm để xem lớn": launch `PagePeekActivity` — translucent, dialog-like activity
  (`Theme.Noteri.Peek`: windowIsTranslucent, dim 0.45, no title, excludeFromRecents, taskAffinity separate so the
  main app is NOT brought up). Shows the page large with pinch-zoom/pan (same renderer as the editor, read-only),
  close on tap outside / back / swipe down; small "Mở trong Noteri" button. Opening animation: scale from the widget
  bounds (`intent.sourceBounds`) to centre, 320ms emphasized.
- Month/Week: day tap → peek sheet (also a translucent activity) with that day's events, to-dos, day colour picker and
  "Thêm việc"; ‹ › change month in place (ActionCallback + state).
- Agenda check buttons: ActionCallback toggles the to-do and updates all widgets.

## Rendering + updates
Bitmaps for page widgets are rendered off-thread at the widget's current size × density (from LocalSize /
appWidgetOptions), cached in cacheDir/widget/<id>.webp, re-rendered when the source page or the style changes, or the
widget is resized. Respect RemoteViews bitmap memory limits (downscale to ≤ 1.5× screen area total).
Update triggers: data changes (repository emits → `GlanceAppWidget.updateAll` debounced 500ms), date change
(ACTION_DATE_CHANGED/TIME_SET), every 30 min for calendar. Dark mode follows system unless style forces one.
Previews for the picker: `previewLayout` + generated previews (Android 15 `setWidgetPreview`) where available.

## Tests
Style serialization, month grid generation (weeks start Monday, 5/6 rows, vi-VN labels), bitmap size calculation,
action callbacks update the repository.
