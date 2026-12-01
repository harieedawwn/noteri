Status: CLAIMED 02:17 UTC
Needs: P06, P07
Touches: app/src/main/java/vn/noteri/feature/export/**, app/src/main/java/vn/noteri/feature/settings/**, app/src/main/java/vn/noteri/core/design/**, app/src/main/java/vn/noteri/core/data/settings/**, app/src/test/**
Model: Sonnet 5.5 · medium — export goes through the existing PageRenderer; settings are plain rows
Chain: no
Deploy: yes · Screenshots: ≤3
Read: docs/spec/features.md#export + #settings, docs/spec/pdf.md (export), docs/DESIGN.md

## Do
Export PDF/PNG (scopes, include-outside-edge, share or save). Fill every Settings row from features.md: custom accent with
contrast-safe palette derivation, library sort/columns, writing options, Hôm nay options, widget list, keep-screen-on,
diagnostics copy. Update release/notes.md.
## Done when
- [ ] Exported PDF keeps page sizes and vector ink (test); palette contrast tests ≥ 4.5:1; screenshots of Settings light/dark.
## Log
