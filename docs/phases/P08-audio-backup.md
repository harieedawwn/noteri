Status: DONE
Needs: P04
Touches: app/src/main/java/vn/noteri/feature/audio/**, app/src/main/java/vn/noteri/feature/backup/**, app/src/test/**, app/src/main/AndroidManifest.xml (RECORD_AUDIO only)
Model: Sonnet 5.5 · medium — file formats and a recorder from an exact spec; golden tests check them
Chain: no
Deploy: no · Screenshots: ≤2
Read: docs/spec/data.md, docs/spec/features.md#audio, legacy-web/js/06-backup.js + doc-JSON parts of 07/08/09/10

## Do
Recorder sheet (AAC .m4a, live waveform, pause/resume), hold-to-record from the create sheet, audio import, player with
scrubbable waveform, AudioMark on pages. Backup v2 (all/folder; "Thêm vào hiện có" / "Thay thế tất cả"), legacy v1 importer
with result summary. Wire Settings → Sao lưu rows.
## Done when
- [x] Golden tests: v2 round-trip byte-equal; v1 import of a test-built file (strokes, text, image, mind map, PDF, audio);
      corrupt files give the right Vietnamese errors; a failed restore leaves data untouched.
## Log
- Backup v2 = zip (`manifest.json` + `docs/<id>/**`), deterministic bytes; restore stages into `files/restore-tmp`, swaps dirs, then one Room transaction; failure rolls files back. Replace wipes rows with existing DAOs (no DAO edits).
- Legacy v1 reader/converter in `feature/backup/legacy`. Strokes -> `pages/0.ink`; text/image/mind-map objs and edges are kept verbatim in `pages/0.legacy.json` because PageObject (P07) does not exist yet.
- Audio: AAC recorder (pause/resume, live bars), library doc kind AUDIO (`audio/clip.<ext>` + `info.json`), player sheet with scrubbable waveform, import via SAF (in recorder sheet), hold-to-record on the create-sheet tile.
- Small edits outside Touches (needed for wiring): AppContainer, SettingsScreen, library Sheets/LibraryOverlays/LibraryHost, strings.xml.
- Local Robolectric tests blocked by Maven 429; tests verified on CI only.
- Follow-up: legacy `text`/`note`/`img`/`node` objs + edges now map to TextBox/ImageObj/MindNode (`LegacyObjects`, written to `pages/0.json`; raw JSON still kept in `0.legacy.json`; groups stay legacy-only). Folder menu has 'Sao lưu thư mục' (BackupDialogs now also shown from LibraryOverlays).
- AudioMark page object (`objects/AudioMarkObject.kt`, serial name `audio`) + registry; tapping one in the editor plays the clip from `posMs` (`SurfaceCallbacks.playAudioMark`).
- AudioMark creation: `RecordMarkBar` (floating pill top-right of the editor): mic starts recording, 'Gắn mốc' remembers the time, check saves the clip as an audio doc and places one mark per time on the visible page (stacked top-left, movable). Leaving the editor mid-recording is not handled specially (marks are dropped; the recording itself is kept only if stopped).
