Status: DONE
Needs: P26
Touches: app/src/main/java/vn/noteri/widget/**, app/src/main/res/xml/widget_*.xml, app/src/main/res/values/strings.xml, app/src/main/java/vn/noteri/feature/calendar/** (countdown entry only), app/src/test/**
Model: Opus 5.5 · medium — Glance layout limits + a small data gap; needs a look at real widget renders
Chain: no
Deploy: yes · Screenshots: ≤6
Read: docs/spec/widgets.md, P22 Log, this file

## Why (user, 2026-12-02, with a photo of the home screen)
- Week widget showed only "T2 30" (fixed in P26: columns used fillMaxSize; month title + week number added). The user
  wants it closer to their reference app: month title header, seven columns with thin dividers, today ringed,
  events listed per day under the date, week number. Make it better than the reference, not a copy.
- Đếm ngược widget: "chả cho pick cái nào". Root cause: the picker lists Hôm nay COUNTDOWN cards, and since P19
  nothing in the app creates them any more (CardType.COUNTDOWN is only referenced in widget/).
- Page / note widget: user "không pick được 1 note". P26 removed `configuration_optional` from countdown, page,
  sticky and folder widgets so the picker opens on add (launchers like HyperOS hide "reconfigure"), and the page
  picker now also lists IMAGE docs. Verify on CI renders; check NOTE pick and empty states.

## Do
1. Countdown: let the config screen create one inline (title + date picker, vi-VN), stored where the widget reads it;
   also offer "Đếm ngược tới sự kiện" from the Lịch day sheet if cheap. Empty state explains in one line.
2. Week widget v2 per the reference (dividers, ring on today, up to 3 event titles per day, overflow "+n").
3. Sticky / page pickers: list all notes and pages, newest first, with search when > 20 items; tap on an empty
   widget opens the config (already for countdown; do the same for page/sticky/folder).
4. Screenshots of the config screens (countdown create, page pick) at 360dp, font 1.3, light + dark.
## Done when
- [ ] A new countdown widget can be set up without leaving the config screen.
- [ ] Week widget shows 7 columns with events on a 4×2 cell.
- [ ] Page and note widgets can pick any doc; empty widget tap opens the picker.
## Log
- 2026-12-02 (part 1, done in the P26 session at the user's request): countdown config creates one inline
  (WidgetPickSection.kt CountdownCreator: name + vi-VN date dialog, "Tạo và chọn" selects it; TodayRepository.addCard
  returns the id; the activity reloads items). Pickers: page and note widgets list every non-audio doc, the widget's own
  kind first, newest first; search field above 20 items. Empty page/sticky/folder/countdown widgets already open the
  config on tap. Screenshots: widget-config-countdown-empty, widget-config-note-many-dark.
- 2026-12-05: week widget v2 shipped in P34 (see its Log). Original remaining note: Do 2 (week widget v2: dividers, ring on today, up to 3 events/day, "+n"); check on a real HyperOS
  launcher that tapping an empty widget opens the config (user said "bấm không có gì xảy ra").
- 2026-12-05 (manager): closed. Remaining review moved to P35, perf to P28, week widget v2 to P34 (QA report, docs/spec/v4).
