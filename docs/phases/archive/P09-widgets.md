Status: DONE
Needs: P05, P06
Touches: app/src/main/java/vn/noteri/widget/**, app/src/main/res/xml/**, app/src/main/res/layout/** (widget previews only), app/src/main/AndroidManifest.xml (widget receivers, config + peek activities), app/src/test/**
Model: Sonnet 5.5 · medium — Glance has hard limits but the spec fixes every decision; previews exist
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/widgets.md (all), docs/DESIGN.md, preview artboards Widgets + WidgetConfig

## Do
All widget types in docs/spec/widgets.md with WidgetRegistry, per-widget style + WidgetConfig activity (live preview),
PagePeekActivity (translucent popup, pinch-zoom, scale-in from sourceBounds, does not bring up the main app), day peek sheet,
action callbacks (to-do toggle, month ‹ ›), bitmap rendering + caching via PageRenderer, update triggers, picker previews,
"Ghim ra màn hình chính" from the library (requestPinAppWidget). Update release/notes.md.
## Done when
- [x] Tests: style serialization, month/week grid, bitmap sizing, callbacks update data.
- [x] Screenshots of each widget layout (Glance preview/test rendering) + config screen; report: "chưa thử trên máy thật" items.
## Log
- Glance 1.2.0. 7 widgets (`widget/`), WidgetStyle in DataStore per id, PageBitmaps cache `cacheDir/widget/<id>_<w>x<h>_<page>_<updatedAt>.webp` (name carries the key instead of `<id>.webp`).
- Glance cannot render off-device: screenshots draw `WidgetMock` (Compose copy used by the config live preview). Real RemoteViews look is untested on a device.
- Deep links `noteri://doc|folder|today` via `AppContainer.incomingLink` + MainActivity/NavHost; "Ghim ra màn hình chính" wired in LibraryOverlays (WidgetPinner, pending content applied by the config screen).
- PDF docs in Page widget use the cover thumbnail (page 0 only). Wallpaper blur only where the system allows reading it, else neutral gradient.
- Design rule test forbids raw dp: sizes live in core/design/WidgetDims.kt.
- Local Robolectric download hit 429, so tests ran on CI only.
