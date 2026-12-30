# Papers

`PaperStyle` (stored by name, append only) has a `group` and, for printed forms, `form = true` (always A4 at its own spacing).
One drawing (`core/design/paper/PaperArt.kt`, forms in `Forms.kt`) serves the editor, thumbnails, previews and exports; units are millimetres on A4 through `Sheet`.
Second and later pages of a form continue as plain writing lines where that makes sense (`page` argument).
