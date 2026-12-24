Status: DONE
Needs: P01
Touches: app/src/main/java/vn/noteri/feature/{update,onboarding,settings,reminders}/**, app/src/main/AndroidManifest.xml, app/src/main/res/xml/**, app/src/main/res/values/strings.xml, app/src/test/**, release/**
Model: Sonnet 5.5 · medium — a fixed three-state dialog, a permission list and a settings skeleton, all specified
Chain: no
Deploy: yes (first install; every later [deploy] will pop the update dialog) · Screenshots: ≤4
Read: docs/spec/update-and-permissions.md (all), docs/DESIGN.md#screens (Settings), preview artboard Update

## Do
- UpdateChecker + three-state update dialog + download + signature check + PackageInstaller, exactly per spec; snooze;
  "Đã cập nhật lên …" snackbar after an update. Unit-test version compare, snooze, json parsing (missing fields).
- Onboarding permissions screen (first launch + Settings → Ứng dụng → Quyền): one "Cho phép tất cả" flow + special-access
  rows + "Để sau". Notification channels created here. `feature/reminders/` scaffolding: AlarmScheduler interface,
  BOOT_COMPLETED/TIME_SET receivers (no reminders yet; P05 fills them).
- Settings skeleton: grouped list screen (sections from DESIGN.md) with working rows for Giao diện (Sáng/Tối/Theo hệ thống,
  Giảm hiệu ứng) and Ứng dụng (Kiểm tra cập nhật, Quyền, Phiên bản); other rows present but routed to "Sắp có" toasts.
  Theme + reduced-effects stored in DataStore and applied app-wide.
- Write release/notes.md for this deploy.
## Done when
- [ ] Screenshots: update dialog in its 3 states (dark + light), onboarding, settings.
- [ ] Deployed APK installs; report tells the user: install link, it installs next to the old NOTERI app, and to test by
      waiting for the next deploy's dialog.
## Log
- Built: update (UpdateInfo/Rules, Checker, Controller, Verifier, Installer, Dialog, Host, Snackbar), onboarding PermissionsScreen,
  reminders scaffolding (NotificationChannels, AlarmScheduler, RescheduleReceiver), Settings skeleton, AppSettings (DataStore;
  lives in feature/settings, not core/data/settings, to stay inside P02 Touches — P04 may move it), theme + reduce-effects applied
  in MainActivity. Screenshots (4, budget): update_available_light, update_downloading_dark, onboarding_dark, settings_light;
  the "Sẵn sàng" state shares layout with "Có bản mới" (only text/buttons differ). Local compile passed; local unit tests blocked
  by Maven 429 (robolectric jar), so CI is the check. Gotcha: the dialog is an in-tree overlay (not Dialog) so the dim is 35%.
