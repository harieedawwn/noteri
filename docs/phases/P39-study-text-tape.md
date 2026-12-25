Status: DONE
Needs: P37, P38
Touches: app/src/main/java/vn/noteri/feature/text/**, app/src/main/java/vn/noteri/feature/editor/objects/**, app/src/main/java/vn/noteri/feature/editor/tools/**, app/src/main/java/vn/noteri/feature/editor/canvas/**, app/src/main/java/vn/noteri/feature/export/**, app/src/main/java/vn/noteri/feature/library/**, app/src/main/java/vn/noteri/core/**, app/src/main/java/vn/noteri/nav/**, app/src/main/AndroidManifest.xml, app/src/main/res/values/**
Model: Opus 5.6 · low — crosses many modules but the behaviour is fully specified
Chain: no
Deploy: yes
Read: docs/spec/v5/principles.md, docs/spec/data.md, docs/spec/features.md

# P39 · Học bằng chữ và băng che

## Goal
The user opens a .md or .txt file (or starts an empty one), studies it by typing, hides what must be remembered, tests themself, and
exports to Word or PDF. On handwritten pages and PDFs a "Băng che" tool hides formulas until tapped.

## Fixed
**Văn bản** (`DocKind.TEXT`, body in `text.md` inside the doc folder, atomic writes, autosave 1 s + on pause, in backup and restore)
- In: "+" → Văn bản; "Mở file" (SAF: text/markdown, text/plain, .md with a generic type); share and open-with from other apps. UTF-8 with or
  without BOM, UTF-16, and Windows-1258 as a fallback. The original file is copied, never changed.
- Editor: one plain Markdown text with live styling (headings, bold, italic, lists, check boxes, quote, code, `==che==`), markers
  dimmed. Enter continues lists; a slim row above the keyboard inserts heading, bold, list, check box, che, and undo/redo.
  Smooth typing with 50,000 characters: style only the changed paragraphs.
- **Học** button, two ways to recall:
  1. *Che từ*: `==…==` parts become blocks; tap reveals one, "Che lại" resets.
  2. *Gõ lại*: pick a heading; its text hides; the user types what they remember; "So sánh" shows both, words that are missing marked.
     Comparison ignores case, punctuation and order of lines. No score, only "thiếu 4 ý" with the lines to look at.
- Library search finds text docs by content (existing FTS table).
- Out: .md, .txt, .docx, PDF. DOCX is written by a small own OOXML zip writer (headings as real styles, bold, italic, lists, quote, code, check boxes);
  no Apache POI. PDF uses the platform PdfDocument with the app font, A4, page numbers. `==che==` exports as highlighted text.

**Băng che** (new tool + object, one file each + registry lines)
- Drag = a straight opaque strip, height from the line under the finger or the size slider, 3 paper colours. Drawn **above** ink and PDF; check the
  layer order first, existing objects may sit under the ink.
- Finger or pen tap in any tool except the tape and eraser toggles it (transparent with a dashed edge when open). ⋯ menu:
  "Che lại tất cả", "Mở tất cả". Open/closed state is not saved: a reopened doc is covered again.
- Move, resize, delete, undo, copy, backup and export (export asks: có băng / không băng, default không) work like other objects.

**Then**: one fresh `critic` pass over P37–P39 on spec gaps, edge cases and data loss, with proof; fix what it finds.

## Done when
- [x] Unit tests: Markdown spans; encodings (UTF-8 BOM, UTF-16, 1258 sample with full diacritics); compare logic; list continuation; TEXT docs survive backup → restore and old backups still open
- [x] Unit test opens the written .docx as zip, parses the XML, checks styles and Vietnamese text; python-docx reads it in the session
- [x] Unit tests: tape codec round-trip, hit test, drawn after strokes (pixel test), covered again on reopen
- [x] Typing test: one character in a 50,000-character doc restyles only its paragraph
- [x] Contact sheet: editor, both study modes, tape closed/open on a formula page and a PDF, export sheet, light + dark, 360 dp
- [x] CI green, `[deploy]`, release/notes.md rewritten

## Not now
- Tables, images inside text docs, spaced-repetition schedules, LaTeX rendering

## Log

### 2026-12-25
**Changed**
- Text documents in `feature/text/`: `Markdown` (one per-line parser for editor, study, exports), `MdStyler` + `MdEditText` + `MdBuffer`, `TextPatch` (Enter,
  format row, undo steps), `Recall`, `TextStore` (file, import, search rows), `DocxWriter`, `TextPdf`. The editor route shows `TextHost` for `DocKind.TEXT`.
- Tape: `TapeObject`, `TapeTool`; `ObjectType.overInk` objects are drawn after the ink, by the surface itself, so lifting one re-renders no tile.
- Critic pass, all 8 findings fixed: `launchMode="singleTask"` (two activities could overwrite one text); old intents are not imported again after process death;
  the eraser skips closed tape; recalled text is keyed by title; damaged UTF-8 no longer read as 1258; back order in Học; text before the first heading;
  no empty document after a failed import.

**Measured** (JVM, 50,000 characters, 6,900 spans): one key about 590 ms with a plain EditText, about 12 ms with `MdBuffer`.

**Gotchas**
- An insert shifts every span behind it and the platform re-flows the layout for each metric span. `MdBuffer` filters those reports; keep new spans marked `MdStyle`.
- Android's own undo does not know our list markers: Ctrl+Z is routed to `TextHistory`.

**Chosen where the spec was open**
- Strip height: written line, else ruled row, else the slider. Hold = select, drag = move, tap in the tape tool = select.
- A pen dot within 0.9 s of a stroke is ink, also on a lifted strip. Covers, widgets and the page strip show strips closed.
- Any missing word makes a line count as a missing idea. Old/new tone placement (hoà/hòa) is equal. Import limit 2 MB. No page widget for texts.
- Outside `Touches`: `MainActivity`, `AppContainer`, `feature/recognize` (skips typed rows), `widget/WidgetConfigActivity` (one line), P29/P38 test expectations (one more tool).

**Not tested**: a real device: Vietnamese keyboards (Telex composing), a pen on tape, share/open-with from other apps, Word itself (python-docx and LibreOffice read the
file), PDF bytes (Robolectric's PdfDocument is a stub; the page drawing is tested).

### Báo cáo
Đã làm: văn bản .md/.txt (soạn, Học, tìm, xuất Word/PDF/.md/.txt), Băng che, soát P37–P39 và sửa 8 lỗi.
Đã kiểm tra: test trên máy build, sheet ảnh, python-docx và LibreOffice đọc file Word, CI xanh ở 1bccffa, bản 2.0.95 phát hành 2026-12-25 02:39 UTC.
Chưa thử được: máy thật, bàn phím tiếng Việt, bút thật trên băng, chia sẻ từ app khác, Microsoft Word, file PDF xuất ra.
Cậu cần làm: cập nhật app; gõ thử văn bản dài; thử băng che bằng bút; chia sẻ một file .md vào Noteri; mở file Word và PDF đã xuất.
Tiếp theo: không còn phase nào sẵn sàng.
