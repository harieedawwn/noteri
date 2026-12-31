# v6 look: icons, dock, folders, covers, widgets

## Icons
- Interface: Phosphor Bold (MIT), one weight, one colour (`NoteriIcons`). Dock: Phosphor Fill (`ToolIcons`) with a bar in the ink colour under the pen tools. Own line drawings only where Phosphor has none (same weight, round caps).
- Folder icons: 95 in 10 groups (`FolderIcons`), found by the folder's name ("Hoá 12" → flask). Stored as an index: `tools/icons/folders.tsv` is append only; 0–24 are the icons from before v6.
- New icon: a line in `tools/icons/*.tsv`, run `gen.py`, one line in `Icons.kt`. Never read or edit `core/design/icons/*.kt`.

## Dock
- The cursor is a circle at the start of the dock and also its handle; there is no other grip. Tap = cursor tool, and the dock folds until only the cursor is left; tap again = it opens, still with the cursor tool. Drag = the dock moves, open or folded.
- Folding never moves the cursor. An opening dock starts at the cursor and shifts only as far as the screen edge needs; that place is what is saved. Every newly opened document starts with the full dock (`DockFold`, `DockMath.fold` / `unfold`).
- The dock keeps its full layout while it folds: only outline, alpha and offset follow `DockFold.progress`; the tiles leave once it rests.
- The chosen tool sits in a strong rounded square. Size (small / normal / large) is a setting, applied as a density around the dock (`DockSized`).

## Typing on the page (`TypingController`, `Typing`, `TypingLayer`)
- Text tool, sticky and mind-map node: one tap puts the object there with the caret in it and the keyboard up. A tap on an existing one with its tool types into it at the tapped letter; under the cursor (and for mind-map nodes) the first tap selects and the second types.
- The canvas draws the text all the time; an invisible `TypingField` over it only holds caret, selection and keyboard, so nothing can jump. The document changes when the session ends: one undo step, none for an object left empty or untouched. Autosave writes the text meanwhile.
- A tap beside it, back, closing the keyboard, another tool, a sheet or leaving ends the session. A drag beside it moves the page.
- `TypingBar` sits on the keyboard: size and bold (a node has neither), then colours with the current one first. The page moves just enough to show the whole object, or the caret's line when it is too big, and goes back afterwards unless the user moved it.

## Library
- Sections fold ("Thư mục", "Ghi chú"); "Mở lại" is off unless the user wants it. Grid or list. A folder shows its shape, icon and name, no counts.
- Covers (`DocCover`, `CoverDims`): a kind is known by its silhouette. Notebook = book with a dark spine; PDF = sheet with a cut corner and red tab; text = sheet with a letter badge; photo = print with a white edge; recording = wide dark card with its waveform; quick note = its own words on coloured paper with a turned corner. The same icon stands next to the date.

## Quick notes (`feature/notes`, `feature/capture`)
- `DocKind.NOTE` with a `text.md` (Markdown boxes `- [ ]`). Notes without that file are older drawn pages and open in the editor.
- One activity (`QuickCaptureActivity`) serves the library, tile, widget and shortcut: a card above the keyboard, saved while typing, no name / paper / folder to choose. A line naming a day or hour offers "Nhắc tôi …" (`NoteHint` → to-do with reminder). "Ghi tiếp" saves and starts the next. Pen mode is remembered. "Mở thành văn bản" only changes the kind; the file stays.
- In the library the card is the note: boxes tick in place.

## Contents, marks, links (`PageMarks`, `feature/links`)
- A page mark is a page object (`PageMark`): it moves, undoes and is saved with its page. Naming a page marks it. Export leaves the ribbon out.
- A link is a page object (`LinkObj`) or `[[name]]` in a text. `docs/<id>/links.txt` remembers targets, so links survive renames and "Nhắc tới ghi chú này" opens no pages. Tapping a note that is already open goes back to it (`openLinked`): two editors on one note would overwrite each other.

## Widgets (`widget/`)
- `NoteriWidget<D>`: `load` + `Draw`; drawn for the exact box (`SizeMode.Exact`). Text is small (`WidgetType`) and rows are counted from the free height, so nothing is cut in half. A day's own colour is always shown as it is (`dayFill`).
- Glance traps, both once shipped: a row or column silently drops children after the tenth; `fillMaxSize` inside a weighted cell lets the first cell take the row. And a live session does not call `provideGlance` again: data is reloaded through `WidgetRefresh`.
- `LiveWidget` draws the real widget in the config screen; `P41WidgetTest` draws it in tests. Picker pictures: run that test, then `python3 tools/widget_previews.py <shots>`.

## Settings
- Pages ≤ 15 rows; every row is in `SettingsIndex` with the words people use; search ranks and forgives one wrong letter; "Bạn đang tìm?" offers three related rows at the end of a page.
