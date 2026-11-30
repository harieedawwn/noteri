Status: TODO
Needs: P03
Touches: app/src/main/java/vn/noteri/feature/audio/**, app/src/main/java/vn/noteri/feature/backup/**, app/src/test/**, app/src/main/AndroidManifest.xml (RECORD_AUDIO only)
Model: Sonnet 5.5 · medium — file formats and recorder from an exact spec; tests check the formats
Chain: ok
Deploy: no · Screenshots: ≤2
Read: docs/spec/data.md, docs/spec/features.md#audio, legacy-web/js/06-backup.js and the doc-JSON parts of 07/08/09/10

## Do
Audio: recorder sheet (MediaRecorder AAC .m4a, waveform from amplitude, pause/resume), quick record from the create
sheet (hold), import audio, player with scrubbable waveform, AudioMark on pages. Backup v2 writer/reader with
"Thêm vào hiện có" / "Thay thế tất cả", folder backup, and the legacy v1 importer (docs/spec/data.md) with a
result summary. Entry points: Settings stubs + library context sheet "Sao lưu thư mục".
## Done when
- [ ] Golden tests: v2 round-trip (docs, folders, today data, binary files byte-equal); v1 import of a test-built file
  with strokes, text, image, mind map, PDF and audio entries; truncated/foreign files give the right Vietnamese errors.
- [ ] Failed restore leaves existing data untouched (test).
## Log
