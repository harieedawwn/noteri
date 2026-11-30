# Noteri design (locked)

Preview the user reviews: https://claude.ai/artifact/JX9trPiJ951i1EVExzYnCy (canvas "Noteri — hướng thiết kế").
Code tokens: `app/src/main/java/vn/noteri/core/design/` (Color.kt, Type.kt, Dimens.kt, Motion.kt). If this file and
the code disagree, this file wins; fix the code.

## Concept: "Góc bàn học" (a study desk)
Real objects from a Vietnamese student's desk: notebooks with cloth spines and an elastic band, lined paper,
blue ballpoint ink ("mực xanh"), a yellow highlighter, washi tape, sticky notes. Used everywhere:
- Library items ARE notebook covers (spine strip on the left, elastic band near the right edge, a paper label
  with the title in the user's chosen cover colour). PDFs show their first page with a "PDF" corner mark.
  Folders are a coloured pocket with two covers peeking out behind it.
- The "Hôm nay" page is a planner: big date, week strip, cards pinned with a strip of washi tape.
- The only accent colour is the ink blue, spent on what the user taps: FAB, selected tool, today's date,
  primary buttons, progress. The highlighter yellow appears only as highlight/tape/sticky note.

## Signature moments (spend motion budget here, keep the rest quiet)
1. Opening a notebook: shared-element container transform from the cover to the editor (cover bounds grow
   into the page; 420ms, `Motion.emphasized`). Predictive back plays it in reverse, following the finger.
2. Library ↔ Hôm nay: HorizontalPager; the hand-drawn underline under the tab labels follows the pager offset
   continuously (not a tween after release). Labels: active alpha 1, inactive 0.45.
3. Tool dock: the selected tool rises 4dp and its tile tints; switching is 200ms `Motion.standard`.
Everything else: press = scale 0.97 over 120ms; lists appear without entrance animations.

## Tokens
Light: bg #FBF7F0 · surface #FFFFFF · surface2 #F2ECE2 · ink #1E2433 · ink2 #5B6170 · line ink@10% ·
accent #2F4FD0 (on-accent #FFFFFF, 6.4:1) · highlighter #FFE066 · tape #FFE066@55% · paperLine #2F4FD0@13% ·
marginLine #C2412D@35% · danger #C2412D.
Dark: bg #14161B · surface #1C1F26 · surface2 #252933 · ink #ECE7DF · ink2 #A5A9B4 · line white@10% ·
accent #8EA4FF (on-accent #10162E) · highlighter #E7C74A · tape #E7C74A@35%. Dark depth = lighter surfaces, no shadows.
Cover colours (user picks per notebook/folder): #3E5BA9 navy · #E07A5F terracotta · #7FA889 sage · #E9C46A mustard ·
#9C89C9 lilac · #5FA8A0 teal · #D98BA0 rose · #2E3440 charcoal. Label paper on covers is always #FBF7F0 with ink text.
Ink colours default set: #24389C blue ink · #1E2433 black · #C2412D red · #2E7D5B green · #7A4BC2 purple.

Type: Google Sans Flex (OFL, bundle the variable TTF from github.com/google/fonts; verify Vietnamese glyphs, else
Be Vietnam Pro). Scale (sp): display 30/700 −0.02em · title 20/600 · headline 17/600 · body 15/400 · label 13/500 ·
caption 12/400. Line height ≥ 1.3 for Vietnamese. Tabular numbers for times, counts, page numbers.
Spacing (dp): 4, 8, 12, 16, 20, 24, 32, 48. Screen padding 20. Grid gap 14 horizontal / 20 vertical.
Radius (dp): cover 6 (spine side) / 12 (open side) · card 20 · small card 16 · button 16 · tool tile 16 · dock 22 · chip 12.
Elevation (light only): soft = 0 1 2 ink@6% + 0 6 16 ink@7%; floating (FAB, dock) = 0 2 4 ink@10% + 0 12 28 ink@16%.
Touch targets ≥ 44dp (48dp preferred) even when the icon is 20–24dp.
Icons: one family, 24dp grid, 1.8dp stroke, round caps (Lucide-style, drawn as ImageVectors in `core/design/Icons.kt`).

## Motion (Motion.kt)
standard = cubic(0.2, 0, 0, 1) 200–300ms · emphasized = cubic(0.32, 0.72, 0, 1) 380–450ms (pager, container
transform) · exit = 80% of enter · press 120ms · springs for drag/fling: dampingRatio 0.85, stiffness Medium,
no overshoot on everyday UI. Interruptible always (Animatable / animate*AsState, never fixed keyframes).
Reduced motion (setting or animator scale 0): keep alpha/colour, drop movement, container transform becomes crossfade.

## Allowed gradients / textures
Only real materials: lined paper (paperLine every 32dp + margin line), grid/dot paper, the subtle cloth shading on a
cover spine (≤ 8% black). Nothing else.

## Bans (all screens)
Glass/blur (the old "Giao diện kính" is dropped: costly and dated), glow, purple-blue gradients, eyebrow labels,
pill buttons (pills only for chips/toggles), emoji, coloured left-border cards, hint boxes and onboarding tours,
entrance animations on every list, hype words (tối ưu, thông minh, trải nghiệm, liền mạch). Headings have no period.
Empty states: one illustration-free line + one action ("Tạo cuốn vở đầu tiên").

## Copy (Vietnamese, sentence case)
Thư viện · Hôm nay · Tạo mới · Vở mới · Nhập PDF · Giấy note · Thư mục mới · Ghi âm · Hoàn tác · Làm lại ·
Bút · Bút dạ · Bút đánh dấu · Tẩy · Chọn vùng · Chữ · Ảnh · Hình · Hiệu chỉnh bút · Lưu độ lệch · Đo lại ·
Kết nối Google Lịch · Việc cần làm · Ghi nhanh · Đếm ngược · Sao lưu · Khôi phục · Xuất PDF · Xuất ảnh.
Errors say what happened + what to do: "Không mở được PDF này. Tệp có thể bị hỏng hoặc có mật khẩu".
