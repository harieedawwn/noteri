Status: TODO
Needs: P05, P06
Touches: app/src/main/java/vn/noteri/feature/export/**, app/src/main/java/vn/noteri/feature/settings/**, app/src/main/java/vn/noteri/core/design/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/test/**
Model: Sonnet 5.5 · medium — export renders through existing renderers; settings are plain screens
Chain: no
Deploy: yes · Screenshots: ≤3
Read: docs/spec/features.md#export and #settings, docs/spec/pdf.md (export), docs/DESIGN.md

## Do
Export PDF/PNG (scopes, include-outside-edge option, share or save), Settings screen (all items in features.md),
custom accent colour picker that derives a contrast-safe palette (unit-test contrast ≥ 4.5:1), dynamic colour option,
library wallpaper with dim slider, reduced-motion switch wired to LocalReducedMotion, keep-screen-on, diagnostics copy.
## Done when
- [ ] Exported PDF of a PDF doc keeps page sizes; ink is vector (test inspects the PDF output size/pages).
- [ ] Palette derivation tests; screenshots of Settings light/dark and a custom-accent home.
## Log
