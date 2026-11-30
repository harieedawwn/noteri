# Architecture

## Layers
UI (Compose screens + ViewModels, `feature/*`) → repositories (`core/data`) → Room + files + DataStore.
ViewModels expose `StateFlow<UiState>` (immutable, `@Immutable` data classes, `ImmutableList` from
kotlinx.collections.immutable). Screens are stateless composables taking state + lambdas, so screenshot
tests can render them with fake state. No DI framework: `AppContainer` (created in `App`) owns db, repos,
stores; ViewModels get it through a small `viewModelFactory { }` helper.

## Navigation
Routes in `nav/Routes.kt` (type-safe, @Serializable). Graph: Home (pager: Library | Today) → Editor(docId, page?)
→ Calibrate, Settings, Search, FolderView(folderId). Deep links for widgets: `noteri://doc/{id}`, `noteri://today`.
Wrap the NavHost in `SharedTransitionLayout`; the library cover and editor root share key `"doc-<id>"`.
Predictive back enabled (`android:enableOnBackInvokedCallback="true"`).

## Model (core/model)
- `Folder(id, parentId?, name, color, sort, createdAt, updatedAt, deletedAt?)`
- `Doc(id, folderId?, kind: NOTEBOOK|PDF|NOTE|IMAGE|AUDIO, title, coverColor, paper: Paper, pageCount,
  lastPage, sort, createdAt, updatedAt, openedAt, deletedAt?)`
- `Paper(style: BLANK|LINED|GRID|DOTS, size: A4|A5|LETTER|SQUARE|INFINITE, color)`
- `Page(docId, index, widthPt, heightPt, background: Paper | PdfPage(n) | Image(fileId))`
- Page content (file, not Room): `strokes` (Ink `Stroke` list, serialized with ink-storage), `objects: List<PageObject>`
  where `sealed interface PageObject { id; bounds; z }` → `TextBox`, `ImageObj`, `Shape(kind, pts, style)`,
  `Arrow(from, to, curve, head)`, `MindNode(text, color)` + `MindEdge`, `AudioMark(clipId, t)`.
  New object type = 1 file in `feature/editor/objects/` + 1 line in `ObjectRegistry`.
- Today data (Room): `Todo`, `QuickNote`, `Countdown`, `TodayCard(type, order, config)`.
Soft delete with `deletedAt` + snackbar "Hoàn tác" (6s), then purge.

## Storage layout (app filesDir)
`docs/<docId>/meta.json` (mirror for backup), `docs/<docId>/pages/<n>.ink` (strokes), `pages/<n>.json` (objects),
`docs/<docId>/source.pdf`, `images/<fileId>.webp`, `audio/<clipId>.m4a`, `thumbs/<docId>.webp`.
All writes: write `*.tmp` then `renameTo` (atomic). Per-doc `Mutex` so autosave and export never race.

## Threads
Main: compose + wet ink only. `Dispatchers.Default.limitedParallelism(2)`: stroke mesh/bitmap caching, PDF tiles.
`Dispatchers.IO`: files/db. PDF renderer: single-thread dispatcher if using PdfRenderer.

## Performance rules
- Committed strokes of a page are drawn into a cached layer (`GraphicsLayer`/`Picture` or bitmap tile) and only
  re-recorded when that page's strokes change. Wet ink goes through `InProgressStrokes` (front buffer).
- Zoom/pan gestures transform the cached layers (graphicsLayer scale/translate) without re-rendering; after the
  gesture settles (150ms), re-render visible pages/tiles at the new scale bucket (1x, 1.5x, 2x, 3x, 4x).
- LazyColumn of pages with stable keys; only visible ±1 pages hold bitmaps. LRU bitmap pool sized to 1/6 of memoryClass.
- No allocation in `onDraw`/pointer loops; reuse `MutableVec`, `Matrix`, `Path`.
- Max refresh rate: request the highest display mode at the same resolution in MainActivity (as the old app did).
- Release build: R8 full mode, resource shrinking. Baseline profile later (P09) if an emulator job is affordable.
