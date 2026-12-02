# P21 recorder — exactly like the old app (legacy-web/js/04-audio.js recStart/recHold/recLock/recPreview)

- Create sheet "Ghi âm" tile: press and HOLD = recording starts after 140ms (haptic tick). While holding: a floating
  recorder bar with timer (tabular), live waveform, "‹ Trượt để huỷ" on the left, a lock target on the right.
  Slide left ≥ 56dp = cancel (bin animation, short haptic). Slide right ≥ 56dp = lock (hands-free). Release without
  sliding = stop and save. A quick tap (< 320ms) also locks (hands-free mode).
- Locked mode: big timer + waveform, Pause/Resume, "Xóa", "Nghe thử" (preview playback with scrubber), "Lưu".
- Saving asks for a name in a small sheet (pre-filled "Ghi âm 2/12, 14:39", can be left), then it appears in the library
  as an audio card (waveform thumbnail, duration) in the current folder.
- Errors: no microphone / permission denied → the legacy Vietnamese messages. Max length 2h; low storage warning.
- Upload audio file stays as a secondary button in the recorder sheet.
- Playback card: play/pause, scrub, speed 1×/1.5×/2×, rename, share.
