Status: CLAIMED 2026-11-30T23:20Z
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
- [ ] Golden tests: v2 round-trip byte-equal; v1 import of a test-built file (strokes, text, image, mind map, PDF, audio);
      corrupt files give the right Vietnamese errors; a failed restore leaves data untouched.
## Log
