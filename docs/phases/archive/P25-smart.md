Status: DONE
Needs: P24
Touches: app/src/main/java/vn/noteri/feature/recognize/**, app/src/main/java/vn/noteri/feature/library/search/**, app/src/main/java/vn/noteri/feature/capture/**, app/src/main/java/vn/noteri/feature/backup/auto/**, app/src/main/java/vn/noteri/core/data/db/**, app/src/main/res/xml/shortcuts.xml, app/src/main/AndroidManifest.xml, app/src/test/**, release/**
Model: Sonnet 5.5 · high — ML Kit integration, FTS search and background work with consent and battery care
Chain: no
Deploy: yes · Screenshots: ≤4
Read: docs/spec/v3/smart.md (all)

## Do
All six items in smart.md (handwriting recognition + FTS search + auto titles with consent, shortcuts + QS tile,
quick-capture popup, resume exactly, weekly auto backup, smart reminders). Update CLAUDE.md "only network call" line
to mention the ML Kit model download. Update release/notes.md.
## Done when
- [x] Search finds a handwritten word in a test page (instrumented-free: feed recognised text through a fake recogniser).
- [x] Screenshots: consent sheet, search results with handwriting matches, quick capture popup.
## Log

- P25 (Sonnet 5.5): all six smart.md items.
  1. Handwriting: `feature/recognize/` (`Recognizer` interface, `MlKitRecognizer` = ML Kit Digital Ink "vi" → "vi-VN" → "en-US",
     `LineGrouper` reads one line at a time, `RecognitionIndexer`, `RecognizeController` consent→download→WorkManager idle+charging 12h).
     Room v6 table `page_text` is FTS4 (`doc` not `docId`: FTS reserves the `docid` alias, it made Room's SQL check fail with
     "vtable constructor failed"). Queries always name the `body` column (`body:cap* body:so*`). `MIGRATION_5_6` copied from schemas/6.json.
     Off = index erased. Untitled docs (blank title) get the first recognised line. Consent sheet: library search offer row + Settings > Viet va ve.
  2. Shortcuts: `res/xml/shortcuts.xml` (capture, new page `noteri://new`, record `noteri://record`, today) + QS tile `QuickTileService`.
  3. Quick capture: `QuickCaptureActivity` (own task, translucent) uses the real `InkSurfaceView`; saves into folder "Ghi nhanh" (debounced 1 s + onStop).
  4. Resume: `Route.Editor.page = RESUME_PAGE (-1)` default → lastPage + `ViewMemory` (zoom/scroll, SharedPreferences). Library row "Mo lai" = last 5 opened (no thumbnails: shared-element key clash).
  5. Auto backup: `feature/backup/auto/` (SAF tree, WorkManager 7 days, keep 4, status on the Sao luu tile).
  6. Smart reminders: `ReminderMath.triggerAt(defaultMin)`, `ImportantDays` (7:00, 3 days before + the day); setting "Nhac viec co gio".
- Gotchas: local Robolectric tests blocked by HTTP 429 on nativeruntime-dist-compat jar → verified by CI. ML Kit package is
  `com.google.mlkit.vision.digitalink` (no `.recognition`). Model download and the Digital Ink "vi" model are NOT tried on a real device.
- CI green on main (run 46916582734); published with a [deploy] commit.
