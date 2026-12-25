# Backup, restore, legacy import

## New backup format `.noteri` v2
A ZIP (stored, not compressed, for PDFs/images/audio; deflate for json/ink): `manifest.json`
`{app:"noteri-android", fmt:2, appVersion, createdAt, scope:"all"|"folder", rootFolderId?, folders:[...], docs:[...],
today:{todos, quickNotes, countdowns, cards}, settings:{...}}` + every file under `docs/<id>/`, `images/`, `audio/`
referenced by those docs. Written with a streaming ZipOutputStream to a SAF `CreateDocument` URI, progress + cancel.
Restore: "Thêm vào hiện có" (new ids on conflict) or "Thay thế tất cả" (confirm). Validate the manifest before touching
data; restore into a temp dir then swap, so a failed restore changes nothing.

Text documents (`kind: "TEXT"`) keep their body in `docs/<id>/text.md` (UTF-8, `\n`), so backups carry it like any other file. An app older than P39
restores such a doc as an empty notebook but keeps the file. Their search rows live in `page_text` (`pageIndex` = part of a long text) and are
rebuilt from the files by `TextStore.syncIndex`.

## Legacy `.noteri` v1 (from the old web app) → import
Binary: 8-byte magic `N O T E R I 0x01 0x00`, then entries until EOF: `[kind u8][keyLen u16][mimeLen u16]
[size u64 as two u32 big-endian hi,lo][key][mime][data]`. kind 0 = UTF-8 string, 1 = blob. First entry key
`manifest` (JSON: {app:'noteri', fmt:1, ver, t, scope, root, folders:[...], docs:[...], set?}), last entry `end`
(JSON {n}). Other keys: `d:<id>` doc JSON (string), `p:<id>` PDF bytes, `i:<id>` image bytes, `a:<id>` audio bytes,
`bg` wallpaper data URL. Reader code: legacy-web/js/06-backup.js (bkRead).
Doc JSON = `{...canvasSettings, strokes, objs, edges}` (see legacy-web/js/07-editor.js save, 09-strokes-objects.js,
08-tools-mindmap.js for field meaning: stroke `p` flat point array, `w` width, colour, tool; objs = text/image/
mindmap nodes; edges = mindmap/arrows). Map: strokes → Ink strokes (StrokeInputBatch with uniform pressure, the
pen/marker/highlighter brush by tool), text → TextBox, images → ImageObj, mind nodes/edges → MindNode/MindEdge,
arrows → Arrow. Unknown fields are kept in a `legacyExtra` JSON so nothing is silently lost; report counts at the end
("Đã nhập 12 vở, 3 PDF, 2 ghi âm. 1 mục không đọc được").
Write golden tests from a small hand-made v1 file built in the test itself.
