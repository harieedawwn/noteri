Status: CLAIMED 2026-12-01T05:05:32Z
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
- [ ] Tests: style serialization, month/week grid, bitmap sizing, callbacks update data.
- [ ] Screenshots of each widget layout (Glance preview/test rendering) + config screen; report: "chưa thử trên máy thật" items.
## Log
