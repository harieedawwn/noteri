# v4: fixes from the QA report (2026-12-05)

Source: `qa-report.md` (Vietnamese, written by another AI that tested the app and read the code). Part I are the
user's own requests; Part II are bugs found by the QA pass. The manager spot-checked ~15 claims against the code and all
held, but every executor still confirms a claim in code before changing it. If a claim is false or already fixed, write
one line in the phase Log and move on.

Already fixed by the manager: DayPeekActivity dropped the "important" flag (II-widget data loss; `setMark` now has no
default for `important`), Settings crash on API < 33 (II.1).

## Keep (do not regress)
- Writing feel and latency: the wet ink path (InProgressStrokesView, brush, MotionEventPredictor, pen offset input) stays
  exactly as P19b left it. No filtering, smoothing or brush changes. Rendering of DRY ink may change, the look may not.
- Pen offset calibration, 2-finger undo / 3-finger redo, Lịch tab, quick capture, handwriting search, in-app update,
  UI sounds, widget system.

## Decisions
| Topic | Decision | Why |
|---|---|---|
| Dock | Never collapses while writing. Collapse only by tapping the Cursor button while Cursor is active (legacy `sel` toggle). | user request; the per-stroke collapse also forced recompositions |
| ShapeTool | Removed from the dock, kept in `hidden` so old docs still render and edit. | user request |
| HoldToShape | Setting "Giữ bút để nắn hình", default off; never on the highlighter. | user called straight-line snapping unnecessary; accidental snaps |
| 2-finger undo | No chip, haptic only. UndoSnack only when undo jumps to another page. | user request |
| 4-finger tap | Default action "none". If chrome is hidden, system back or a tap on the top edge shows it again first. | users got stuck without a back button |
| Copy as image | Removed (button, action, `CopyAsImage.kt`). | user request; it was also buggy |
| PDF engine | `PlatformPdfSource` (PdfRenderer) is the default. androidx.pdf only as a fallback for files PdfRenderer rejects, with a 4 s timeout and cancellable (no `runBlocking`). | the sandbox service can hang forever |
| Dry ink cache | Tiles (512 px, at the zoom bucket) with dirty-tile updates; objects on their own layer. The old whole-page bitmap path stays behind a constant for a one-line rollback. | memory and upload cost grew with zoom |
| Low-end mode | Setting "Chế độ mượt" (Cài đặt → Hiệu năng). Default on when `isLowRamDevice` or total RAM < 4 GB. Never lowers ink resolution. | user request |
| Widgets | No `maxResize*`; `SizeMode.Responsive` with layouts per size. | user cannot drag them to full size |
| Calendar accounts | Pick which accounts/calendars show and which one new events go to, in Cài đặt → Lịch and from the Lịch header. | user request |

## Map: report section → phase
| Phase | Report items |
|---|---|
| P28 render performance | I.5.4, I.6 (all except dock collapse), II.2, II.10, II.15 (ViewState units, onDetached) |
| P29 editor input & chrome | I.2, I.3, I.4, I.5.2, I.7, I.8, I.9.5, II.15 (ZoomPan fling, group duplicate, TextEditSheet/sticky) |
| P30 PDF import, leaving a page, save safety | I.9.1–9.4, I.10, II.8, II.15 (camera target, PageStrip) |
| P31 data & system bugs | II.3–7, II.9, II.11–14, II.17 |
| P32 compact UI, landscape, create sheet | I.1, I.5 (except 5.2, 5.4), II.16 (scaffold padding, update capsule) |
| P33 Google Calendar accounts, permissions, reminders | I.12, I.13, II.16 (reminders, calendar swipe vs pager) |
| P34 widgets v3 | I.11, plus P27's remaining week-widget work |
| P35 final QA | re-check every item above on screenshots, portrait and landscape |
