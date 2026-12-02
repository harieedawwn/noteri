# P18 ink quality — crisp at any zoom, nicer writing, smart highlighter

The user loves the current low latency and says their handwriting "looks good" here. Keep both. Goals: no pixels at
any zoom, even nicer strokes "without the user noticing a change", highlighter that never washes out text.

## 1. Why strokes pixelate (root cause)
`canvas/PageLayers.kt` rasterises each page's committed strokes into ONE bitmap whose resolution is capped by a pixel
budget; zooming scales that bitmap, so at 3–6× you see pixels. Fix with resolution-independent layers:
- Record committed strokes of each page into a `RenderNode` (API 29+) / `Picture` (API 28) in PAGE coordinates.
  Display lists replay at the current transform, so the GPU rasterises at screen resolution at every zoom: crisp, and
  pan/zoom only changes the node transform (no re-record). Re-record only the page whose strokes changed; for single
  added strokes append to a small "recent" node and merge into the page node lazily (every ~50 strokes or on idle).
- Very heavy pages (> ~6k strokes or measured replay > 6ms): split the page into 4 horizontal bands, one node each,
  and cull bands outside the viewport.
- Keep the existing bitmap path only for thumbnails/widgets/export (`renderBitmap`).
- Wet ink stays on `InProgressStrokes` (front buffer) — unchanged latency. Make sure the dry stroke handoff draws the
  vector version at the same transform so nothing "jumps" when a stroke finishes.
- Test: render a page at zoom 1× and 6× into a bitmap of the screen size; edge sharpness at 6× (max gradient across a
  stroke edge) must be ≥ the 1× value. Frame time budget measured with the debug overlay: pan at 6× on a 2k-stroke page ≤ 8ms.

## 2. Writing feel ("viết chơi mà chữ tự nhiên đẹp")
Invisible improvements, each behind `WritingFeel` constants (no new settings except the existing "Độ mượt nét"):
- **Adaptive smoothing (One Euro filter)** on input positions before Ink: strong smoothing when slow (removes tremor in
  small letters), almost none when fast (no lag). Params fc_min ≈ 1.0 Hz, beta ≈ 0.007 (px/s), tuned by "Độ mượt nét".
  Keep Ink motion prediction on so latency does not grow.
- **Custom BrushFamily "Bút mực"** built with BrushBehavior (ink 1.0 custom brush API, `@ExperimentalInkCustomBrushApi`):
  size ← pressure (damped, 0.6–1.25×), size ← speed (fast strokes thin slightly to ~0.85×, like a real ballpoint/gel pen),
  taper the first/last ~2mm of each stroke. Finger input (no pressure) gets speed-only behaviour so it still looks alive.
  If the custom API is not usable in 1.0, fall back to StockBrushes.pressurePen and keep the filter.
- **Micro-refine after lift** (always on, very subtle): 120ms after a stroke ends, replace it with a
  re-fitted version (Catmull-Rom → resampled at 1.5px, corner-preserving: keep points where the turn angle > 35°).
  Max displacement 0.6px, so shape never changes visibly; only jaggies disappear. Never during palm/finger pan.
- **"Làm thẳng dòng"** in the lasso menu: fits a baseline through the selected words (PCA on stroke bounds) and
  rotates/levels them; plus "Làm gọn" = refine with stronger settings. Inspired by Apple's Smart Script Straighten/Refine.

## 3. Smart highlighter ("bôi qua chữ đen thì chữ đen phải nổi lên")
Root cause: highlighter strokes are composited in a MULTIPLY layer against a TRANSPARENT page layer (PDF/image pages
render ink with withPaper=false, and images are drawn above ink), so the multiply has nothing to multiply with and the
yellow is laid over text with normal alpha — exactly what the old app also did to uploaded images.
Fix (render order per page): paper → PDF tile / page background → images and objects → HIGHLIGHT layer composited
over everything below it → pen ink → selection UI. Highlight blend:
- light paper/background (luminance > 0.5): `BlendMode.MULTIPLY` (white becomes the colour, black stays black);
- dark paper (board/dark themes): `BlendMode.SCREEN` with the colour darkened to ~45% L (dark becomes tinted, white text
  stays white).
Pick per page from the paper colour; for PDF/image pages sample the tile's average luminance once.
The user's own pen ink is never under the highlight. Highlighter keeps hold-to-straighten (old app's hsInit).
Test: highlight across black text on an image → pixel under text stays within 8% of pure black.

## 4. Eraser like the old app
Popup options "Từng phần" (partial: splits strokes, removes only covered input points) and "Cả nét" (stroke eraser).
Implement partial erase by splitting `StrokeInputBatch` runs whose points fall outside the eraser capsule (no need for
ink 1.1). Undoable as one command per gesture.

## 5. Done when
Crisp at 6×, latency unchanged (measure: first wet-ink frame ≤ 1 frame after ACTION_DOWN as before), highlight test passes,
partial eraser tests, user can't see the refine but jagged test strokes get smoother (unit test on noisy synthetic circle:
curvature variance drops ≥ 30% with max displacement ≤ 0.6px).

## 2026-12-02 user verdict on P18: REVERT the writing-feel part
The user found writing clearly worse after P18 and wants the previous feel back. Do not change the pen input path,
smoothing, prediction or brush without an explicit request and an A/B build the user tests first. See P19b.
