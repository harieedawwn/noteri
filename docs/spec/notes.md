# Research notes (Dec 2026, checked by the manager; re-verify versions only if a build fails)

- Android Gradle Plugin 9.2.x: min Gradle 9.4.1, max API 37, JDK 17+, built-in Kotlin (do NOT apply
  org.jetbrains.kotlin.android; still apply org.jetbrains.kotlin.plugin.compose). KGP dependency 2.3.10.
  KSP must match the Kotlin version; with built-in Kotlin use KSP2.
- Compose BOM 2026.08.00 = Compose 1.12 (needs AGP ≥ 9.1.1, compileSdk 37). Has SharedTransitionLayout,
  deferred transitions for predictive back, MeshGradient (not used).
- androidx.ink 1.0.0 stable (Dec 2025): ink-authoring(-compose) `InProgressStrokes` (front-buffered low-latency
  wet ink), ink-brush (StockBrushes: pressure pen, marker, highlighter), ink-rendering `CanvasStrokeRenderer`,
  ink-geometry (hit tests, `MutableParallelogram`, partitioned mesh), ink-strokes, ink-storage (compact
  serialization of StrokeInputBatch). 1.1.0-alpha adds partial ("cut") eraser and BrushFamily serialization;
  stay on 1.0.0 stable unless a phase says otherwise.
- androidx.pdf 1.0.0-beta01 (Aug 2026): reading/rendering backported to minSdk 28 via its own document service;
  has PdfViewer composable and EditablePdfViewerFragment (ink annotations). We render pages ourselves (tiles)
  so our ink engine stays one system; use its PdfDocument loader if the API fits, else android.graphics.pdf.PdfRenderer
  (one page open at a time, not thread-safe: wrap in a single-thread dispatcher).
- Calendar: android.provider.CalendarContract (READ_CALENDAR / WRITE_CALENDAR). Google accounts on the phone sync
  into it, so Google Calendar works with no OAuth, no API key, offline. Instances table for recurring events.
- Home-screen widgets: Jetpack Glance (appwidget). Keep widgets light: read Room/Calendar in GlanceAppWidget.provideGlance.
- Claude Code cloud sessions cannot reach Google Maven/Gradle by default (proxy 403). The user must allow the
  domains listed in CLAUDE.md, or the executor builds via GitHub Actions and reads logs with `gh`.
- Legacy app: vanilla JS in legacy-web/js. Storage: IndexedDB 'noteri' store 'k', keys d:<id> (doc JSON),
  p:<id> pdf blob, i:<id> image, a:<id> audio, bg wallpaper. Backup format v1 documented in docs/spec/data.md.
