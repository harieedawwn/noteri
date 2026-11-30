# In-app update notice + first-run permissions

## Update notice (preview artboard "Update")
- CI publishes, next to Noteri.apk on the `app` release, `update.json`:
  `{"versionCode":48,"versionName":"2.0.48","title":"Có gì mới","notes":["…","…"],"image":"<url or empty>",
  "apk":"https://github.com/harieedawwn/noteri/releases/download/app/Noteri.apk","minSdk":28}`.
  The notes come from `release/notes.md` in the repo (Vietnamese, ≤ 5 short lines, one change per line, written for
  the user, updated in every `[deploy]` commit; CI turns each non-empty line into a notes entry). Optional hero image `release/hero.png` (e.g. a screenshot collage) is
  uploaded as `hero.png` and referenced.
- App: `feature/update/UpdateChecker` fetches
  https://github.com/harieedawwn/noteri/releases/download/app/update.json on start (at most every 6h, and from
  Settings → Ứng dụng → "Kiểm tra cập nhật"), HttpURLConnection, 10s timeout, no library. If versionCode > installed and
  not snoozed: show the dialog (material card, title "Có bản cập nhật", "Noteri <ver> đã sẵn sàng", hero image, "Có gì mới"
  + notes, buttons "Cập nhật ngay" / "Để sau"). "Để sau" snoozes that version for 24h.
- One dialog, three states (the user showed this exact flow from another app; copy it):
  1. Có bản mới: title "Có bản cập nhật", subtitle "Noteri 2.0.48 đã sẵn sàng để tải", divider, "Có gì mới" label,
     hero image, bold heading (first notes line or "Có gì mới"), the notes, then two full-width stacked text buttons
     separated by hairlines: "Tải về ngay" (bold, accent) / "Để sau".
  2. Đang tải: subtitle becomes "Đang tải Noteri 2.0.48…" with a thin progress bar (4dp, rounded, accent on
     surface2) right under it; the content stays; buttons collapse to one "Hủy" (cancels the download).
     Height changes animate (animateContentSize, Motion.standard).
  3. Sẵn sàng: subtitle "Noteri 2.0.48 đã sẵn sàng để cài", buttons "Cài ngay" (bold, accent) / "Để sau".
     "Cài ngay" hands off to the system installer, whose own "Bạn có muốn cập nhật ứng dụng này?" confirm appears on
     top (we cannot and should not skip it). A downloaded APK is kept, so after "Để sau" the next launch opens
     straight in state 3 for the same version.
  Download: DownloadManager (or a coroutine HttpURLConnection stream, whichever gives smooth progress) into
  getExternalFilesDir("updates"), verify size and that the APK's package name + signing cert match ours before
  offering install. Install via `PackageInstaller` session (ACTION_VIEW + FileProvider fallback).
  Dialog look: centred card, radius 28, material (blur) in both themes, dims the app behind at 35%. If "Cài ứng dụng không
  rõ nguồn" is off, deep-link to `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` for our package and resume after return.
- After an update installs, the first launch shows a small "Đã cập nhật lên 2.0.48" snackbar with "Xem có gì mới".
- INTERNET permission is used ONLY for this. No analytics, no other network calls.

## First-run permissions ("mới vô hỏi quyền hết")
On first launch (and from Settings → Ứng dụng → Quyền), one calm screen "Cho phép để Noteri làm được hết việc" listing
rows with icon + one-line reason + state (Đã cho phép / Cho phép):
| Permission | Why (row text) |
|---|---|
| POST_NOTIFICATIONS (33+) | Nhắc việc và lịch đúng giờ |
| READ_CALENDAR + WRITE_CALENDAR | Hiện và thêm lịch Google |
| RECORD_AUDIO | Ghi âm trong ghi chú |
| CAMERA | Chụp ảnh chèn vào trang |
| SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM (31+) | Nhắc chính xác từng phút (special access → settings page) |
| REQUEST_INSTALL_PACKAGES | Tự cài bản cập nhật (special access → settings page) |
| READ_MEDIA_IMAGES not needed | photo picker needs no permission; do not ask |
One primary button "Cho phép tất cả" requests all runtime permissions in a single `RequestMultiplePermissions` call,
then walks the special-access ones one by one (each opens its system page; on return the row updates). "Để sau" skips.
Never block the app if denied; features re-ask with a short sheet when used.

## Reminders / notifications (used by Hôm nay and widgets)
Channels: "Nhắc việc" (high), "Lịch" (default), "Cập nhật" (low). To-dos and day notes may have a time + reminder offset;
AlarmManager exact alarms (fallback inexact if denied) → notification with "Xong" and "Nhắc lại 10 phút" actions.
Re-schedule all alarms on BOOT_COMPLETED and TIME_SET. Calendar events: optional "Nhắc lịch Google trong Noteri" (off by
default, since Google Calendar already notifies).
