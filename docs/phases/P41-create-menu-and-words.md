Status: BLOCKED
Needs: P40
Touches: feature/library/Create*, core/design/CreateDims.kt, res/values/strings*.xml
Model: Sonnet 5.6 · medium — picture is locked, wording is a merge, tests prove it
Chain: no
Deploy: yes
Read: docs/spec/v6/create.md

# P41 · Create menu with character, one voice for all words

Waiting for two things from the user: the letter he picks in `docs/ref/v6-create-menu.jpg`, and the rewritten words (saved by the manager as `docs/ref/words.txt`).

## Goal
He called the current create menu tidy but without any style. Rebuild it to the picked picture. And every word in the app reads calm, clear and consistent.

## Fixed
- Seven kinds, all equal in size and rank: Trang, Note, Ghi âm, PDF, Ảnh, Văn bản, Thư mục. Names only, no captions, no "Viết ngay / Chọn giấy" pair.
- "Trang" opens the paper setup with the last paper already chosen. Holding Ghi âm still records at once.
- Names everywhere: "Trang vở" → "Trang"; "Ghi nhanh" and "Giấy note" → "Note" (library, filter, widgets, tile, shortcuts, sticky tool, settings search).
- `docs/ref/words.txt` has lines `key = text`; `key#n` or `key#other` = array or plural entry. Only listed keys change. A line that loses a placeholder
  (`%1$s`…) is skipped and named in the Log. Old words stay findable in `SettingsIndex`.
- If the words are longer than their place, fix the wording, not the type size.

## Done when
- [ ] Contact sheet beside the reference: menu in Sáng, Dịu, Tối, landscape, tablet, font 1.3
- [ ] Script check: every key still exists and placeholders match the old text
- [ ] No "Trang vở", "Ghi nhanh", "Giấy note" left in `res/values`; captions of the menu and other unused strings removed
- [ ] CI green, `release/notes.md` rewritten

## Not now
- New features

## Log
