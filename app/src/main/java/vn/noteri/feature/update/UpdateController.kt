package vn.noteri.feature.update

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.feature.settings.AppSettings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** What the update dialog shows. One dialog, these states (docs/spec/update-and-permissions.md). */
sealed interface UpdateUi {
    data object None : UpdateUi
    data class Available(val info: UpdateInfo) : UpdateUi
    data class Downloading(val info: UpdateInfo, val progress: Float?) : UpdateUi
    data class Ready(val info: UpdateInfo, val file: File) : UpdateUi
    data class Updated(val info: UpdateInfo?, val versionName: String) : UpdateUi
    data class WhatsNew(val info: UpdateInfo) : UpdateUi
}

class UpdateController(
    private val context: Context,
    private val settings: AppSettings,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Real state; the dialog ([ui]) only shows an available/downloading/ready update after the user tapped the capsule. */
    private val _state = MutableStateFlow<UpdateUi>(UpdateUi.None)
    private val _open = MutableStateFlow(false)
    /** Version the user put off with "Để sau" in this process: no auto pop-up for it again until restart. */
    private var dismissedCode: Int? = null
    val ui: StateFlow<UpdateUi> = combine(_state, _open) { s, open -> UpdateRules.dialogState(s, open) }
        .stateIn(scope, SharingStarted.Eagerly, UpdateUi.None)
    /** Library header capsule: "Bản mới đã sẵn sàng" (downloaded) or "Có bản mới" (metered, tap to download). */
    val capsule: StateFlow<UpdateCapsule> = _state.map { UpdateRules.capsuleOf(it) }
        .stateIn(scope, SharingStarted.Eagerly, UpdateCapsule.None)
    /** The last download failed: the dialog shows a short error above the "Tải về ngay" button. */
    private val _failed = MutableStateFlow(false)
    val downloadFailed: StateFlow<Boolean> = _failed.asStateFlow()
    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()
    private var job: Job? = null
    private var pendingInstall: File? = null

    private val installedCode: Int
        get() = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
    private val installedName: String
        get() = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    private val dir: File get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "updates")

    /** On launch: re-evaluate the last known info, then check the network if it is stale. */
    fun start() {
        scope.launch {
            val p = settings.current()
            val code = installedCode
            if (p.lastSeenCode in 1 until code) {
                val last = UpdateRules.parse(p.lastInfoJson)?.takeIf { it.versionCode == code }
                _state.value = UpdateUi.Updated(last, installedName)
            }
            settings.setLastSeen(code)
            UpdateRules.parse(p.lastInfoJson)?.let { evaluate(it, honourSnooze = true) }
            if (UpdateRules.shouldCheck(p.lastCheck, clock())) check(manual = false)
        }
    }

    /** Silent check (launch, 6h, or the daily worker): never opens the dialog; downloads by itself on an unmetered network. */
    suspend fun backgroundCheck() { if (_state.value !is UpdateUi.Downloading) check(manual = false, background = true) }

    private fun metered(): Boolean =
        context.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true

    /** Capsule tapped: open the dialog; on a metered network that is also the go-ahead to download. */
    fun openDialog() {
        _open.value = true
        if (_state.value is UpdateUi.Available) download()
    }

    /** Fetch update.json. [manual] ignores the snooze and reports no-update through [checkResult]. */
    suspend fun check(manual: Boolean, background: Boolean = false): CheckResult {
        if (!manual && _checking.value) return CheckResult.UpToDate // launch + resume fired together: one fetch
        _checking.value = true
        try {
            val text = UpdateChecker.fetch() ?: return CheckResult.Failed
            val info = UpdateRules.parse(text) ?: return CheckResult.Failed
            settings.setLastCheck(clock(), UpdateRules.encode(info))
            val newer = evaluate(info, honourSnooze = false)
            // A new build pops the dialog at once (P26, user request), unless "Để sau" was tapped for this version in
            // this session; launch/resume checks are throttled by UpdateRules.CHECK_EVERY_MS so this costs ~nothing.
            // The daily worker never opens the dialog, and it leaves a version alone that the user put off ("Để sau").
            if (newer && !background && (manual || info.versionCode != dismissedCode)) _open.value = true
            val p = settings.current()
            val snoozed = UpdateRules.isSnoozed(info, p.snoozedCode, p.snoozedUntil, clock())
            if (newer && !manual && !(background && snoozed) && _state.value is UpdateUi.Available && !metered()) download()
            return if (newer) CheckResult.Available else CheckResult.UpToDate
        } finally {
            _checking.value = false
        }
    }

    private suspend fun evaluate(info: UpdateInfo, honourSnooze: Boolean): Boolean {
        if (!UpdateRules.isNewer(info, installedCode, Build.VERSION.SDK_INT)) {
            if (_state.value is UpdateUi.Available || _state.value is UpdateUi.Ready) _state.value = UpdateUi.None
            return false
        }
        val file = apkFile(info)
        val ready = withContext(Dispatchers.IO) { file.exists() && ApkVerifier.isOurs(context, file) }
        if (_state.value is UpdateUi.Downloading) return true
        if (ready) {
            _state.value = UpdateUi.Ready(info, file)
            return true
        }
        _state.value = UpdateUi.Available(info)
        return true
    }

    private fun apkFile(info: UpdateInfo) = File(dir, "Noteri-${info.versionCode}.apk")

    fun download() {
        val info = (_state.value as? UpdateUi.Available)?.info ?: return
        _failed.value = false
        _state.value = UpdateUi.Downloading(info, null)
        job = scope.launch(Dispatchers.IO) {
            val target = apkFile(info)
            val part = File(dir, target.name + ".part")
            try {
                dir.mkdirs()
                dir.listFiles()?.filter { it != part && it.name != target.name }?.forEach { it.delete() }
                val c = URL(info.apk).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000
                c.readTimeout = 20_000
                try {
                    if (c.responseCode != 200) error("http ${c.responseCode}")
                    val total = c.contentLengthLong
                    var done = 0L
                    c.inputStream.use { input ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var lastEmit = 0L
                            while (isActive) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                val now = clock()
                                if (total > 0 && now - lastEmit > 100) {
                                    lastEmit = now
                                    _state.value = UpdateUi.Downloading(info, done.toFloat() / total)
                                }
                            }
                        }
                    }
                    if (!isActive) { part.delete(); return@launch }
                    if (total > 0 && part.length() != total) error("size")
                } finally {
                    c.disconnect()
                }
                // renameTo fails on some filesystems when the target exists, so replace it explicitly.
                java.nio.file.Files.move(part.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                if (!ApkVerifier.isOurs(context, target)) {
                    target.delete()
                    error("verify")
                }
                _state.value = UpdateUi.Ready(info, target)
            } catch (_: Exception) {
                part.delete()
                if (isActive) { _failed.value = true; _state.value = UpdateUi.Available(info) }
            }
        }
    }

    fun cancelDownload() {
        val info = (_state.value as? UpdateUi.Downloading)?.info ?: return
        job?.cancel()
        _state.value = UpdateUi.Available(info)
    }

    /** "Để sau": hide the dialog; the capsule stays. */
    fun later() {
        _open.value = false
        val v = (_state.value as? UpdateUi.Available)?.info?.versionCode ?: (_state.value as? UpdateUi.Ready)?.info?.versionCode
        if (v != null) scope.launch { settings.snooze(v, clock() + UpdateRules.SNOOZE_MS) }
        dismissedCode = (_state.value as? UpdateUi.Available)?.info?.versionCode
            ?: (_state.value as? UpdateUi.Ready)?.info?.versionCode ?: (_state.value as? UpdateUi.Downloading)?.info?.versionCode ?: dismissedCode
        if (_state.value is UpdateUi.Updated) _state.value = UpdateUi.None
    }

    fun dismissUpdated() { _state.value = UpdateUi.None }

    fun showWhatsNew() {
        val u = _state.value as? UpdateUi.Updated
        _state.value = u?.info?.let { UpdateUi.WhatsNew(it) } ?: UpdateUi.None
    }

    /** "Cài ngay". Sends the user to the unknown-sources page first when needed and resumes in [onResume]. */
    fun install() {
        val file = (_state.value as? UpdateUi.Ready)?.file ?: return
        if (!ApkInstaller.canInstall(context)) {
            pendingInstall = file
            ApkInstaller.openUnknownSourcesSettings(context)
            return
        }
        installInBackground(file)
    }

    /** Copying a ~13 MB APK into the installer session must not block the main thread (ANR). */
    private fun installInBackground(file: File) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ApkInstaller.install(context, file) }.isSuccess }
            if (!ok) { withContext(Dispatchers.IO) { file.delete() }; _state.value = UpdateUi.None }
        }
    }

    fun onResume() {
        // Returning to the app also checks, but only when the last check is older than CHECK_EVERY_MS.
        scope.launch {
            if (_state.value !is UpdateUi.Downloading && !_checking.value &&
                UpdateRules.shouldCheck(settings.current().lastCheck, clock())) check(manual = false)
        }
        val f = pendingInstall ?: return
        if (ApkInstaller.canInstall(context)) {
            pendingInstall = null
            installInBackground(f)
        }
    }

    enum class CheckResult { Available, UpToDate, Failed }
}
