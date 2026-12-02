Status: CLAIMED 2026-12-02T15:13Z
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
- [ ] Search finds a handwritten word in a test page (instrumented-free: feed recognised text through a fake recogniser).
- [ ] Screenshots: consent sheet, search results with handwriting matches, quick capture popup.
## Log
