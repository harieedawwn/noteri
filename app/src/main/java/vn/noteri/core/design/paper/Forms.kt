package vn.noteri.core.design.paper

/**
 * Practice versions of the papers Vietnamese students sit exams on. They follow the layout of the real ones (fields, rows,
 * answer blocks) so the hand learns the page, and say "luyện tập" so nobody takes them for the real form.
 * Sources: docs/spec/v6/papers.md. Only the first page carries the header; the next pages are ruling.
 */
internal object Forms {
    private const val ROW = PaperArt.LINE_MM
    private const val W = Sheet.WIDTH
    private const val L = 12f
    private const val R = W - 12f

    /** Giấy thi tự luận: candidate part, cut line, score part, then the answer. */
    fun essayExam(s: Sheet, page: Int) {
        if (page > 0) { s.rules(ROW, ROW * 2); s.margin(PaperArt.MARGIN_MM); return }
        s.text(L, 13f, "Kỳ thi tốt nghiệp THPT", 4.2f, bold = true); s.text(L, 18.5f, "Giấy thi luyện tập", 3.4f)
        s.field(L, 28f, "Hội đồng thi:", 92f); s.field(L, 36f, "Bài thi / môn thi:", 92f); s.field(L, 44f, "Ngày thi:", 92f)
        s.field(L, 54f, "Họ và tên thí sinh:", 128f); s.field(L, 62f, "Ngày sinh:", 66f); s.field(70f, 62f, "Phòng thi:", 128f)
        s.text(98f, 28f, "Số báo danh"); s.cells(98f, 31f, 8, 6f)
        s.box(134f, 48f, R - 134f, 20f); s.text(137f, 53f, "Cán bộ coi thi 1", 3.2f); s.vLine((134f + R) / 2, 48f, 68f, Print.FORM); s.text((134f + R) / 2 + 3f, 53f, "Cán bộ coi thi 2", 3.2f)
        s.box(156f, 10f, R - 156f, 30f); s.text((156f + R) / 2, 16f, "Số phách", 3.4f, align = 0)
        s.dashed(73f); s.text(W / 2, 77.4f, "Phần dưới dùng khi rọc phách, không ghi tên", 2.8f, align = 0)
        s.box(L, 81f, R - L, 21f)
        for (x in listOf(46f, 80f, 120f, 160f)) s.vLine(x, 81f, 102f, Print.FORM)
        s.text(29f, 86f, "Điểm bằng số", 3.2f, align = 0); s.text(63f, 86f, "Điểm bằng chữ", 3.2f, align = 0)
        s.text(100f, 86f, "Cán bộ chấm 1", 3.2f, align = 0); s.text(140f, 86f, "Cán bộ chấm 2", 3.2f, align = 0); s.text(179f, 86f, "Số phách", 3.2f, align = 0)
        s.text(W / 2, 110f, "Bài làm", 4.6f, align = 0, bold = true)
        s.rules(ROW, 119f); s.margin(PaperArt.MARGIN_MM, 112f)
    }

    /** Giấy kiểm tra trên lớp: school, name, score and the teacher's remark. */
    fun classTest(s: Sheet, page: Int) {
        if (page > 0) { s.rules(ROW, ROW * 2); s.margin(PaperArt.MARGIN_MM); return }
        s.field(L, 14f, "Trường:", 104f); s.field(110f, 14f, "Ngày:", R)
        s.field(L, 23f, "Họ và tên:", 134f); s.field(140f, 23f, "Lớp:", R)
        s.field(L, 32f, "Bài kiểm tra môn:", 134f); s.field(140f, 32f, "Thời gian:", R)
        s.box(L, 38f, R - L, 26f); s.vLine(52f, 38f, 64f, Print.FORM)
        s.text(32f, 43.5f, "Điểm", 3.8f, align = 0, bold = true); s.text(56f, 43.5f, "Lời phê của thầy cô", 3.8f, bold = true)
        s.text(W / 2, 72f, "Bài làm", 4.6f, align = 0, bold = true)
        s.rules(ROW, 79f); s.margin(PaperArt.MARGIN_MM, 74f)
    }

    /** Answer sheet for IELTS Writing: name, date, rows, and the four marks at the foot. */
    fun ieltsWriting(s: Sheet, task: Int, page: Int) {
        val foot = s.height - 20f
        if (page == 0) {
            s.text(L, 14f, "IELTS Writing, Task $task", 5f, bold = true); s.text(L, 20f, if (task == 1) "Practice sheet · 20 minutes · at least 150 words" else "Practice sheet · 40 minutes · at least 250 words", 3.2f)
            s.field(L, 31f, "Candidate name", 112f, 3.4f); s.text(118f, 31f, "Candidate no.", 3.4f); s.cells(142f, 25.5f, 6, 6.2f)
            s.field(L, 40f, "Test date", 66f, 3.4f); s.box(74f, 36.6f, 4f, 4f); s.text(80f, 40f, "Academic", 3.4f); s.box(102f, 36.6f, 4f, 4f); s.text(108f, 40f, "General Training", 3.4f)
            s.hLine(45f, p = Print.STRONG, width = 0.4f)
        }
        s.rules(ROW, if (page == 0) 55f else ROW * 2, foot - 2f, L, R)
        s.box(L, foot, R - L, 11f)
        val names = listOf("Words", if (task == 1) "TA" else "TR", "CC", "LR", "GRA", "Band"); val cw = (R - L) / names.size
        names.forEachIndexed { i, n -> if (i > 0) s.vLine(L + i * cw, foot, foot + 11f, Print.FORM); s.text(L + i * cw + 2f, foot + 4.4f, n, 3f) }
    }

    /** IELTS Listening / Reading: 40 numbered answers with a mark column. */
    fun ieltsAnswers(s: Sheet) {
        s.text(L, 14f, "IELTS answer sheet", 5f, bold = true); s.text(L, 20f, "Practice sheet · 40 questions", 3.2f)
        s.box(120f, 9f, 4f, 4f); s.text(126f, 12.4f, "Listening", 3.6f); s.box(150f, 9f, 4f, 4f); s.text(156f, 12.4f, "Reading", 3.6f)
        s.field(120f, 21f, "Correct", 156f, 3.4f); s.text(157f, 21f, "/ 40", 3.4f); s.field(170f, 21f, "Band", R, 3.4f)
        s.field(L, 31f, "Candidate name", 112f, 3.4f); s.field(120f, 31f, "Date", R, 3.4f)
        val row = 12.2f; val top = 38f; val cw = (R - L) / 2 - 3f
        for (c in 0..1) {
            val x = L + c * (cw + 6f)
            s.box(x, top, cw, row * 20); s.vLine(x + 11f, top, top + row * 20, Print.FORM); s.vLine(x + cw - 11f, top, top + row * 20, Print.FORM)
            for (r in 0..19) { if (r > 0) s.hLine(top + r * row, x, x + cw, Print.FORM, 0.2f); s.text(x + 5.5f, top + r * row + row / 2 + 1.3f, "${c * 20 + r + 1}", 3.6f, align = 0) }
        }
    }
}
