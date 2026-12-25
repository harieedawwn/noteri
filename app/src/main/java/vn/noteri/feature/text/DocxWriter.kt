package vn.noteri.feature.text

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A small Word file writer: headings, bold, italic, lists, check boxes, quote and code as real Word styles,
 * `==che==` as yellow highlight. Only the parts Word needs; no library.
 */
object DocxWriter {
    fun write(text: String, out: OutputStream) {
        val body = StringBuilder(); val nums = ArrayList<Pair<Int, Int>>()
        body(text, body, nums)
        ZipOutputStream(out).use { z ->
            fun part(name: String, xml: String) { z.putNextEntry(ZipEntry(name)); z.write((HEAD + xml).toByteArray()); z.closeEntry() }
            part("[Content_Types].xml", TYPES)
            part("_rels/.rels", RELS)
            part("word/_rels/document.xml.rels", DOC_RELS)
            part("word/styles.xml", styles())
            part("word/numbering.xml", numbering(nums))
            part("word/document.xml", "<w:document $W><w:body>$body<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>" +
                "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" w:header=\"567\" w:footer=\"567\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>")
        }
    }

    /** [nums] collects (depth, first number) of every numbered list, so each one starts where the text says. */
    private fun body(text: String, sb: StringBuilder, nums: MutableList<Pair<Int, Int>>) {
        val open = HashMap<Int, Pair<Int, Int>>()   // depth → (numId, last number)
        for ((s, l) in Markdown.parse(text)) {
            if (l.kind == MdKind.FENCE) continue
            // Only text at the left edge ends a list; a blank line between items does not.
            if (l.kind != MdKind.NUMBER && l.kind != MdKind.BLANK) {
                if (l.kind == MdKind.BULLET || l.kind == MdKind.CHECK) open.keys.removeAll { it >= l.level } else open.clear()
            }
            val props = when (l.kind) {
                MdKind.HEADING -> style("Heading${l.level}")
                MdKind.QUOTE -> style("Quote")
                MdKind.CODE -> style("Code")
                MdKind.BULLET -> style("ListBullet") + num(BULLETS, l.level)
                MdKind.CHECK -> style("ListParagraph") + "<w:ind w:left=\"${360 * (l.level + 1)}\" w:hanging=\"360\"/>"
                MdKind.NUMBER -> {
                    open.keys.removeAll { it > l.level }
                    val run = open[l.level]?.takeIf { l.number > it.second || l.number == it.second && l.number <= 1 }
                    val id = run?.first ?: run { nums += l.level to l.number; FIRST_NUM + nums.size - 1 }
                    open[l.level] = id to l.number
                    style("ListNumber") + num(id, l.level)
                }
                else -> ""
            }
            sb.append("<w:p>")
            if (props.isNotEmpty()) sb.append("<w:pPr>").append(props).append("</w:pPr>")
            if (l.kind == MdKind.CHECK) sb.append("<w:r><w:t xml:space=\"preserve\">").append(if (l.checked) "☑ " else "☐ ").append("</w:t></w:r>")
            for (r in Markdown.runs(s, l)) run(r, l.kind == MdKind.CODE, sb)
            sb.append("</w:p>")
        }
    }

    private fun run(r: MdRun, codeLine: Boolean, sb: StringBuilder) {
        val p = StringBuilder()
        if (MdMark.CODE in r.marks && !codeLine) p.append("<w:rStyle w:val=\"CodeChar\"/>")
        if (MdMark.BOLD in r.marks) p.append("<w:b/>")
        if (MdMark.ITALIC in r.marks) p.append("<w:i/>")
        if (MdMark.CLOZE in r.marks) p.append("<w:highlight w:val=\"yellow\"/>")
        sb.append("<w:r>")
        if (p.isNotEmpty()) sb.append("<w:rPr>").append(p).append("</w:rPr>")
        r.text.split('\t').forEachIndexed { i, t ->
            if (i > 0) sb.append("<w:tab/>")
            if (t.isNotEmpty()) sb.append("<w:t xml:space=\"preserve\">").append(escape(t)).append("</w:t>")
        }
        sb.append("</w:r>")
    }

    /** XML text; characters XML 1.0 forbids (stray control codes, broken surrogates) are dropped or Word refuses the file. */
    internal fun escape(s: String): String {
        val sb = StringBuilder(s.length + 16)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '&' -> sb.append("&amp;")
                c == '<' -> sb.append("&lt;")
                c == '>' -> sb.append("&gt;")
                c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate() -> { sb.append(c).append(s[i + 1]); i++ }
                c.isSurrogate() || c < ' ' && c != '\t' || c == '\uFFFE' || c == '\uFFFF' -> Unit
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString()
    }

    private fun style(id: String) = "<w:pStyle w:val=\"$id\"/>"
    private fun num(id: Int, level: Int) = "<w:numPr><w:ilvl w:val=\"$level\"/><w:numId w:val=\"$id\"/></w:numPr>"

    private fun styles(): String {
        fun para(id: String, name: String, p: String, r: String, next: String = "") =
            "<w:style w:type=\"paragraph\" w:styleId=\"$id\"><w:name w:val=\"$name\"/><w:basedOn w:val=\"Normal\"/>$next<w:qFormat/><w:pPr>$p</w:pPr><w:rPr>$r</w:rPr></w:style>"
        val normal = "<w:next w:val=\"Normal\"/>"
        return "<w:styles $W><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"Arial\" w:hAnsi=\"Arial\" w:cs=\"Arial\" w:eastAsia=\"Arial\"/><w:sz w:val=\"23\"/><w:lang w:val=\"vi-VN\"/></w:rPr></w:rPrDefault>" +
            "<w:pPrDefault><w:pPr><w:spacing w:after=\"80\" w:line=\"288\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults>" +
            "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/><w:qFormat/></w:style>" +
            (1..6).joinToString("") { n -> para("Heading$n", "heading $n", "<w:keepNext/><w:spacing w:before=\"${280 - n * 20}\" w:after=\"80\"/><w:outlineLvl w:val=\"${n - 1}\"/>", "<w:b/><w:sz w:val=\"${H_SIZE[n - 1]}\"/>", normal) } +
            para("ListParagraph", "List Paragraph", "<w:contextualSpacing/>", "") +
            para("ListBullet", "List Bullet", "<w:contextualSpacing/>", "") +
            para("ListNumber", "List Number", "<w:contextualSpacing/>", "") +
            para("Quote", "Quote", "<w:pBdr><w:left w:val=\"single\" w:sz=\"18\" w:space=\"8\" w:color=\"9AA5D8\"/></w:pBdr><w:ind w:left=\"360\"/>", "<w:i/><w:color w:val=\"555555\"/>") +
            para("Code", "Code", "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"F1F1F1\"/><w:spacing w:after=\"0\"/>", "<w:rFonts w:ascii=\"Consolas\" w:hAnsi=\"Consolas\" w:cs=\"Consolas\"/><w:sz w:val=\"20\"/>") +
            "<w:style w:type=\"character\" w:styleId=\"CodeChar\"><w:name w:val=\"Code Char\"/><w:rPr><w:rFonts w:ascii=\"Consolas\" w:hAnsi=\"Consolas\" w:cs=\"Consolas\"/><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"F1F1F1\"/></w:rPr></w:style></w:styles>"
    }

    private fun numbering(nums: List<Pair<Int, Int>>): String {
        fun levels(f: (Int) -> String) = (0..8).joinToString("") { n ->
            "<w:lvl w:ilvl=\"$n\"><w:start w:val=\"1\"/>${f(n)}<w:lvlJc w:val=\"left\"/><w:pPr><w:ind w:left=\"${360 * (n + 1)}\" w:hanging=\"360\"/></w:pPr></w:lvl>"
        }
        return "<w:numbering $W><w:abstractNum w:abstractNumId=\"0\"><w:multiLevelType w:val=\"hybridMultilevel\"/>${levels { "<w:numFmt w:val=\"bullet\"/><w:lvlText w:val=\"${if (it % 2 == 0) "•" else "–"}\"/>" }}</w:abstractNum>" +
            "<w:abstractNum w:abstractNumId=\"1\"><w:multiLevelType w:val=\"hybridMultilevel\"/>${levels { "<w:numFmt w:val=\"decimal\"/><w:lvlText w:val=\"%${it + 1}.\"/>" }}</w:abstractNum>" +
            "<w:num w:numId=\"$BULLETS\"><w:abstractNumId w:val=\"0\"/></w:num>" +
            nums.withIndex().joinToString("") { (i, n) ->
                "<w:num w:numId=\"${FIRST_NUM + i}\"><w:abstractNumId w:val=\"1\"/><w:lvlOverride w:ilvl=\"${n.first}\"><w:startOverride w:val=\"${n.second}\"/></w:lvlOverride></w:num>"
            } + "</w:numbering>"
    }

    private const val BULLETS = 1
    private const val FIRST_NUM = 2
    private val H_SIZE = intArrayOf(36, 30, 27, 25, 23, 23)
    private const val HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
    private const val W = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
    private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val WML = "application/vnd.openxmlformats-officedocument.wordprocessingml"
    private const val TYPES = "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/word/document.xml\" ContentType=\"$WML.document.main+xml\"/><Override PartName=\"/word/styles.xml\" ContentType=\"$WML.styles+xml\"/>" +
        "<Override PartName=\"/word/numbering.xml\" ContentType=\"$WML.numbering+xml\"/></Types>"
    private const val RELS = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"$REL/officeDocument\" Target=\"word/document.xml\"/></Relationships>"
    private const val DOC_RELS = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"$REL/styles\" Target=\"styles.xml\"/><Relationship Id=\"rId2\" Type=\"$REL/numbering\" Target=\"numbering.xml\"/></Relationships>"
}
