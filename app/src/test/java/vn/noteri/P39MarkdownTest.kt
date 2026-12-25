package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.feature.text.DocxWriter
import vn.noteri.feature.text.Markdown
import vn.noteri.feature.text.MdKind
import vn.noteri.feature.text.MdMark
import vn.noteri.feature.text.Patch
import vn.noteri.feature.text.Recall
import vn.noteri.feature.text.TextDecode
import vn.noteri.feature.text.TextExport
import vn.noteri.feature.text.TextHistory
import vn.noteri.feature.text.TextPatches
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.text.Normalizer
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** P39, the pure half: Markdown, encodings, list continuation, undo steps, recall comparison, Word file. */
class P39MarkdownTest {
    private fun marks(s: String) = Markdown.line(s).spans.map { Triple(it.mark, s.substring(it.innerStart, it.innerEnd), it.width) }

    @Test fun spans() {
        assertEquals(listOf(Triple(MdMark.BOLD, "đậm", 2), Triple(MdMark.ITALIC, "nghiêng", 1), Triple(MdMark.CLOZE, "che", 2), Triple(MdMark.CODE, "x*y", 1)),
            marks("a **đậm** b *nghiêng* c ==che== d `x*y`"))
        assertEquals(listOf(Triple(MdMark.CLOZE, "là **m** nhé", 2), Triple(MdMark.BOLD, "m", 2)), marks("khối lượng ==là **m** nhé=="))
        assertEquals(listOf(Triple(MdMark.BOLD, "*cả hai*", 2), Triple(MdMark.ITALIC, "cả hai", 1)), marks("***cả hai***"))
        assertEquals(listOf(Triple(MdMark.ITALIC, "a **b** c", 1), Triple(MdMark.BOLD, "b", 2)), marks("*a **b** c*"))
        // Formulas and names are not marks.
        for (s in listOf("2 * 3 * 4", "a == b == c", "snake_case_name", "**chưa đóng", "====", "x \\*không\\* y", "", "**", "=")) assertTrue(s, marks(s).isEmpty())
        assertEquals("x *không* y", Markdown.plain("x \\*không\\* y", Markdown.line("x \\*không\\* y")))
    }

    @Test fun lines() {
        fun k(s: String) = Markdown.line(s).let { Triple(it.kind, it.level, it.content) }
        assertEquals(Triple(MdKind.HEADING, 2, 3), k("## Chương 1"))
        assertEquals(Triple(MdKind.PARA, 0, 0), k("#hashtag"))
        assertEquals(Triple(MdKind.BULLET, 1, 4), k("  - con"))
        assertEquals(Triple(MdKind.NUMBER, 0, 4), k("12. mười hai"))
        assertEquals(Triple(MdKind.CHECK, 0, 6), k("- [x] xong")); assertTrue(Markdown.line("- [x] xong").checked); assertFalse(Markdown.line("- [ ] chưa").checked)
        assertEquals(Triple(MdKind.QUOTE, 0, 2), k("> trích")); assertEquals(MdKind.PARA, k("3.14 là pi").first)
        assertEquals(listOf(MdKind.FENCE, MdKind.CODE, MdKind.FENCE, MdKind.HEADING), Markdown.parse("```\n# không phải tiêu đề\n```\n# A").map { it.second.kind })
    }

    private val viet = "Đạo hàm của hàm số: ắ ằ ẳ ẵ ặ ế ề ể ễ ệ ố ồ ổ ỗ ộ ớ ờ ở ỡ ợ ứ ừ ử ữ ự ý ỳ ỷ ỹ ỵ í ì ỉ ĩ ị Đ đ ư Ư ơ Ơ\nDòng hai"

    @Test fun encodings() {
        val bom8 = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals(viet, TextDecode.decode(viet.toByteArray()))
        assertEquals(viet, TextDecode.decode(bom8 + viet.toByteArray()))
        assertEquals(viet, TextDecode.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + viet.toByteArray(Charsets.UTF_16LE)))
        assertEquals(viet, TextDecode.decode(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + viet.toByteArray(Charsets.UTF_16BE)))
        assertEquals("Ha noi, a b", TextDecode.decode("Ha noi, a b".toByteArray(Charsets.UTF_16LE)))
        assertEquals("a\nb\nc", TextDecode.decode("a\r\nb\rc".toByteArray())); assertEquals("", TextDecode.decode(ByteArray(0)))
        assertNull(TextDecode.decode(byteArrayOf(0x50, 0x4B, 3, 4, 0, 0, 0, 1, 7)))

        val cut = viet.toByteArray().copyOf(20)
        assertTrue("a file cut inside a character keeps its text", TextDecode.decode("Đạo hàm của hàm số".toByteArray() + 0xE1.toByte())!!.startsWith("Đạo hàm của hàm số")); assertTrue(TextDecode.decode(cut)!!.startsWith("Đạo hàm"))

        // Windows-1258 as Windows writes it: base letter (â ê ô ă ơ ư đ are single bytes) + a separate tone mark.
        val tones = "\u0300\u0301\u0303\u0309\u0323"
        val old = viet.map { c ->
            val d = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
            Normalizer.normalize(d.filter { it !in tones }, Normalizer.Form.NFC) + d.filter { it in tones }
        }.joinToString("")
        val bytes = old.toByteArray(Charset.forName("windows-1258"))
        assertFalse("the sample fits the code page", bytes.contains('?'.code.toByte()))
        assertEquals(viet, TextDecode.decode(bytes))
    }

    private fun enter(before: String): String {
        val t = before.replaceFirst("|", "\n"); val at = before.indexOf('|') + 1
        val p = TextPatches.afterEnter(t, at) ?: return t.substring(0, at) + "|" + t.substring(at)
        return StringBuilder(t).replace(p.start, p.end, p.text).insert(p.selStart, "|").toString()
    }

    @Test fun enterContinuesLists() {
        assertEquals("- a\n- |", enter("- a|"))
        assertEquals("  * a\n  * |sau", enter("  * a|sau"))
        assertEquals("9. a\n10. |", enter("9. a|")); assertEquals("1) a\n2) |", enter("1) a|"))
        assertEquals("- [x] a\n- [ ] |", enter("- [x] a|")); assertEquals("> a\n> |", enter("> a|"))
        // An empty item ends the list; plain text, headings and a cursor inside the marker get nothing.
        assertEquals("- a\n|", enter("- a\n- |")); assertEquals("- [ ] a\n|", enter("- [ ] a\n- [ ] |"))
        assertEquals("a\n|", enter("a|")); assertEquals("# a\n|", enter("# a|")); assertEquals("\n|- a", enter("|- a"))
        assertNull(TextPatches.afterEnter("- a\n", 4, fenced = true))
    }

    private fun Patch.on(s: String) = StringBuilder(s).replace(start, end, text).toString()

    @Test fun formatButtons() {
        assertEquals("a **đậm** b", TextPatches.wrap("a đậm b", 2, 5, "**").on("a đậm b"))
        assertEquals("a đậm b", TextPatches.wrap("a **đậm** b", 4, 7, "**").on("a **đậm** b")); assertEquals("a đậm b", TextPatches.wrap("a **đậm** b", 2, 9, "**").on("a **đậm** b"))
        // Spaces at the edges stay outside, or the mark would not count.
        assertEquals("a ==đậm== b", TextPatches.wrap("a đậm b", 1, 6, "==").on("a đậm b"))
        assertEquals("the word at the cursor", "a ==đậm== b", TextPatches.wrap("a đậm b", 3, 3, "==").on("a đậm b"))
        TextPatches.wrap("a ", 2, 2, "==").let { assertEquals("a ====", it.on("a ")); assertEquals(4, it.selStart) }
        assertEquals("- ==một==\n- ==hai==", TextPatches.wrap("- một\n- hai", 0, 11, "==").on("- một\n- hai"))
        var s = "tựa"
        for (want in listOf("# tựa", "## tựa", "### tựa", "tựa")) { s = TextPatches.heading(s, s.length).on(s); assertEquals(want, s) }
        for (want in listOf("- [ ] tựa", "- [x] tựa", "tựa")) { s = TextPatches.check(s, s.length).on(s); assertEquals(want, s) }
        assertEquals("- a\n- b", TextPatches.bullets("a\nb", 0, 3).on("a\nb")); assertEquals("a\nb", TextPatches.bullets("- a\n- b", 0, 7).on("- a\n- b"))
        assertEquals("- a", TextPatches.bullets("1. a", 4, 4).on("1. a"))
        TextPatches.bullets("a\nb", 3, 3).let { assertEquals("a\n- b", it.on("a\nb")); assertEquals(5, it.selStart) }
    }

    @Test fun undoTakesBackWordsAndEnterWithItsMarker() {
        val h = TextHistory(); val t = StringBuilder(); var now = 0L
        fun put(at: Int, cut: Int, s: String, join: Boolean = false) { val b = t.substring(at, at + cut); t.replace(at, at + cut, s); now += 100; h.record(at, b, s, now, join) }
        // Telex: "viê" replaces "vie" while composing.
        put(0, 0, "v"); put(1, 0, "i"); put(2, 0, "e"); put(0, 3, "viê"); put(3, 0, "t"); put(0, 4, "việt"); put(4, 0, " "); put(5, 0, "nam")
        put(8, 0, "\n"); put(9, 0, "- ", join = true)
        val states = ArrayList<String>()
        fun back() { h.undo()!!.let { t.replace(it.start, it.start + it.after.length, it.before) }; states += t.toString() }
        while (h.canUndo) back()
        assertEquals(listOf("việt nam", "việt ", ""), states)
        while (h.canRedo) h.redo()!!.let { t.replace(it.start, it.start + it.before.length, it.after) }
        assertEquals("việt nam\n- ", t.toString())
        repeat(3) { back() }; put(0, 0, "mới"); assertFalse("typing drops the redo steps", h.canRedo)
    }

    private fun gaps(original: List<String>, typed: String) = Recall.compare(original, typed).map { l -> l.missing.map { l.text.substring(it) } }

    @Test fun recallComparesIdeasNotSpelling() {
        val src = listOf("Đạo hàm là giới hạn của tỉ số.", "Hàm số liên tục tại x = 0", "E = mc²", "hòa bình")
        assertEquals("order, case and punctuation do not count", List(4) { emptyList<String>() },
            gaps(src, "e=mc2\nHÀM SỐ, liên tục tại x=0!\nhoà bình\nđạo hàm: là giới hạn của tỉ số"))
        assertEquals(listOf(listOf("của tỉ số"), emptyList(), listOf("E = mc²"), listOf("hòa bình")), gaps(src, "đạo hàm là giới hạn\nhàm số liên tục tại x = 0"))
        // A word that belongs to another line does not hide the gap.
        assertEquals(listOf(emptyList(), listOf("hàm")), gaps(listOf("hàm số chẵn", "hàm lẻ"), "hàm số chẵn\nlẻ"))
        // One typed line may hold two ideas; decomposed input equals composed.
        assertEquals(listOf(emptyList<String>(), emptyList()), gaps(listOf("sông Hồng", "sông Đà"), Normalizer.normalize("Sông Đà và sông Hồng", Normalizer.Form.NFD)))
        assertEquals(listOf(listOf("+")), gaps(listOf("a + b"), "a b")); assertEquals(listOf(listOf("một hai")), gaps(listOf("một hai"), ""))
    }

    @Test fun recallSections() {
        val s = Recall.sections("mở đầu\n# A\n- ==ý== **một**\n## A1\ný hai\n# B\n\n# C\ný ba")
        assertEquals(listOf("" to listOf("mở đầu"), "A" to listOf("ý một", "A1", "ý hai"), "A1" to listOf("ý hai"), "C" to listOf("ý ba")), s.map { it.title to it.lines })
        assertEquals(listOf(""), Recall.sections("chỉ có chữ").map { it.title }); assertTrue(Recall.sections("\n# Chỉ tựa\n").isNotEmpty())
        assertTrue(Recall.sections("").isEmpty())
        // What was typed for B stays with B when a section appears above it; equal titles stay apart.
        fun keyOf(text: String, line: String) = Recall.sections(text).first { line in it.lines }.key
        assertEquals(keyOf("# A\na\n# B\nb", "b"), keyOf("# Mới\nm\n# A\na\n# B\nb", "b")); assertTrue(keyOf("# A\na\n# A\nb", "a") != keyOf("# A\na\n# A\nb", "b"))
    }

    @Test fun compareStaysQuickOnAWholeBook() {
        val src = List(1000) { "ý số $it nói về định luật thứ ${it * 7} của chương" }
        val t = System.nanoTime()
        val r = Recall.compare(src, src.reversed().joinToString("\n"))
        assertTrue(r.all { it.missing.isEmpty() })
        assertTrue("${(System.nanoTime() - t) / 1_000_000} ms", System.nanoTime() - t < 20_000_000_000)
    }

    private val sample = "# Định luật Newton\nLực **bằng** ==khối lượng *nhân* gia tốc== & `F<ma`\n\n1. một\n2. hai\n   - con\n3. ba\n\nxen giữa\n\n1. lại từ đầu\n- gạch\n- [x] xong\n- [ ] chưa\n> trích dẫn\n```\nint a = 1;\n```\nký tự lạ \u0001 😀"

    @Test fun docxIsARealWordFile() {
        val bytes = ByteArrayOutputStream().also { DocxWriter.write(sample, it) }.toByteArray()
        // python-docx reads the same file in the session (docs/phases/P39).
        File("build/p39").mkdirs(); File("build/p39/sample.docx").writeBytes(bytes)
        val parts = HashMap<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; parts[e.name] = z.readBytes() } }
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val xml = parts.mapValues { f.newDocumentBuilder().parse(it.value.inputStream()) }
        assertEquals(setOf("[Content_Types].xml", "_rels/.rels", "word/document.xml", "word/styles.xml", "word/numbering.xml", "word/_rels/document.xml.rels"), xml.keys)
        val w = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        val styles = xml.getValue("word/styles.xml").getElementsByTagNameNS(w, "style").let { l -> List(l.length) { (l.item(it) as org.w3c.dom.Element).getAttributeNS(w, "styleId") } }
        val ps = xml.getValue("word/document.xml").getElementsByTagNameNS(w, "p").let { l -> List(l.length) { l.item(it) as org.w3c.dom.Element } }
        fun style(p: org.w3c.dom.Element) = p.getElementsByTagNameNS(w, "pStyle").let { if (it.length == 0) "" else (it.item(0) as org.w3c.dom.Element).getAttributeNS(w, "val") }
        fun numId(p: org.w3c.dom.Element) = (p.getElementsByTagNameNS(w, "numId").item(0) as org.w3c.dom.Element).getAttributeNS(w, "val")
        assertTrue(ps.map(::style).filter { it.isNotEmpty() }.all { it in styles })
        assertEquals("Heading1" to "Định luật Newton", style(ps[0]) to ps[0].textContent)
        assertEquals("Lực bằng khối lượng nhân gia tốc & F<ma", ps[1].textContent)
        assertEquals(3, ps[1].getElementsByTagNameNS(w, "highlight").length)
        val nums = ps.filter { style(it) == "ListNumber" }.map(::numId)
        assertEquals("1-2-3 is one list around its nested bullet, the next 1 starts another", listOf(nums[0], nums[0], nums[0]), nums.take(3)); assertTrue(nums[3] != nums[0])
        assertEquals("☑ xong", ps.first { "xong" in it.textContent }.textContent)
        assertNotNull(ps.firstOrNull { style(it) == "Code" && it.textContent == "int a = 1;" }); assertNotNull(ps.firstOrNull { style(it) == "Quote" })
        assertEquals("ký tự lạ  😀", ps.last().textContent)
    }

    @Test fun plainText() = assertEquals("Tựa\nđậm che\n- a\n  2. b\n☑ c", TextExport.plain("# Tựa\n**đậm** ==che==\n- a\n  2. b\n- [x] c"))
}
