package vn.noteri.feature.text

import java.io.OutputStream

enum class TextFormat(val ext: String, val mime: String) {
    PDF("pdf", "application/pdf"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    MD("md", "text/markdown"),
    TXT("txt", "text/plain"),
}

object TextExport {
    /** [look] = fonts and paper colours for the PDF. */
    fun write(text: String, format: TextFormat, look: MdLook, out: OutputStream) = when (format) {
        TextFormat.MD -> out.write(text.toByteArray())
        // Notepad on Windows only trusts UTF-8 with a BOM.
        TextFormat.TXT -> out.write(("\uFEFF" + plain(text)).toByteArray())
        TextFormat.DOCX -> DocxWriter.write(text, out)
        TextFormat.PDF -> TextPdf(look).layout(text).write(out)
    }

    /** The text without any Markdown marks; lists and check boxes keep a readable sign. */
    fun plain(text: String): String = Markdown.parse(text).filter { it.second.kind != MdKind.FENCE }.joinToString("\n") { (s, l) ->
        val lead = "  ".repeat(if (l.kind == MdKind.HEADING) 0 else l.level)
        val head = when (l.kind) {
            MdKind.BULLET -> "$lead- "
            MdKind.NUMBER -> "$lead${l.number}. "
            MdKind.CHECK -> lead + if (l.checked) "☑ " else "☐ "
            MdKind.QUOTE -> "  "
            else -> ""
        }
        head + Markdown.plain(s, l)
    }
}
