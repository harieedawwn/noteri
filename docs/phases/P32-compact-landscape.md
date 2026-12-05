Status: CLAIMED 2026-12-05T20:32Z
Needs: P29, P30
Touches: app/src/main/java/vn/noteri/core/design/**, core/design/components/**, feature/library/** (not DragReorder.kt, LibraryOverlays.kt), feature/editor/ui/** (sizes and placement only), feature/editor/EditorScreen.kt (insets), feature/home/** or HomeScreen.kt, LargeTitleScaffold*, feature/search/SearchScreen.kt (grid only), app/src/test/**
Model: Opus 5.5 · medium — layout and colour taste across many screens; screenshots decide
Chain: no
Deploy: yes · Screenshots: ≤10
Read: docs/spec/v4/README.md, docs/spec/v4/qa-report.md §I.1, §I.5, §II.16, docs/DESIGN.md; load skill art-direction

## Do
1. Global size: scale Dimens/EditorTokens/FloatingTabBar tokens down ~10% (touch targets stay ≥ 44dp hit area).
   Change tokens only; no hard-coded dp outside core/design.
2. `compactHeight` (window height ≤ 480dp): top bar ~44dp, dock buttons ~40dp with the dock on the side edge by default
   (unless the user placed it), dock bottom margin small. Sheets: max height = window, scrollable, 2–3 columns where
   rows are short (§I.5.3). Adaptive grid: columns from width (≈ 160–200dp per card) in Library, Folder, Search (§I.5.6).
   Insets: displayCutout + horizontal navigation bars on every scaffold; settings lists end above the nav bar and IME
   (§I.5.5, §II.16). Update capsule never covers the collapsed title (§II.16).
3. `NoteriSheet`: opens fully (`skipPartiallyExpanded`), scrolls (§I.1, §I.5.3).
4. CreateSheet colours from `NoteriTheme.colors` (§I.1): six tones derived from the current accent hue in OKLCH (hue
   offsets spread around the wheel, lightness/chroma per mode: Sáng, Dịu, Tối, pure-hue palettes), still clearly
   distinct from each other; no hex constants in CreateDims/CreateArt. Landscape: all six visible without scrolling.

## Done when
- [ ] Screenshots portrait + landscape (phone 393×851 and 851×393): home, editor with dock, create sheet in Sáng, Dịu,
      Tối and one palette, brush sheet, settings page end. Compare with the v3 canvas artboards.
- [ ] `DesignRulesTest` passes; slop scan clean.

## Log
