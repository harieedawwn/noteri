# P25 smart features (manager's proposals, user said "tự thêm vào")

1. **Handwriting search + automatic titles**: ML Kit Digital Ink Recognition (on-device; language model "vi" (verify it is in the ML Kit base-models list; else use "en" + diacritic-insensitive search) downloaded
   once, ~20MB, with the user's consent on first use — this is the only other network use; say so in the consent sheet).
   Recognise pages in the background (idle + charging), store text per page in an FTS4 table; library search finds
   handwriting ("cấp số cộng" finds the handwritten page). Untitled pages get their first recognised line as the title
   (user can rename). Opt-out in Settings → Viết và vẽ → "Nhận dạng chữ viết tay".
2. **App shortcuts** (long-press the icon): Trang mới, Ghi âm, Ghi nhanh, Lịch hôm nay. Quick Settings tile "Ghi nhanh".
3. **Quick capture popup**: Ghi nhanh widget/shortcut opens a translucent card with a small ink page (same engine) over
   whatever is on screen; saves into the "Ghi nhanh" folder; no full app launch.
4. **Resume exactly**: reopening a page restores page, zoom and scroll; the Library "Gần đây" row shows the last 5.
5. **Auto backup**: weekly .noteri v2 to a user-chosen folder (SAF persisted permission), keep the last 4; status on the
   Sao lưu tile.
6. **Smart reminders**: tasks with a time but no reminder get a default reminder (setting); important days notify
   at 7:00 three days before and on the day.
