package vn.noteri.feature.update

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val _ui = MutableStateFlow<UpdateUi>(UpdateUi.None)
    val ui: StateFlow<UpdateUi> = _ui.asStateFlow()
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
                _ui.value = UpdateUi.Updated(last, installedName)
            }
            settings.setLastSeen(code)
            UpdateRules.parse(p.lastInfoJson)?.let { evaluate(it, honourSnooze = true) }
            if (UpdateRules.shouldCheck(p.lastCheck, clock())) check(manual = false)
        }
    }

    /** Fetch update.json. [manual] ignores the snooze and reports no-update through [checkResult]. */
    suspend fun check(manual: Boolean): CheckResult {
        _checking.value = true
        try {
            val text = UpdateChecker.fetch() ?: return CheckResult.Failed
            val info = UpdateRules.parse(text) ?: return CheckResult.Failed
            settings.setLastCheck(clock(), UpdateRules.encode(info))
            return if (evaluate(info, honourSnooze = !manual)) CheckResult.Available else CheckResult.UpToDate
        } finally {
            _checking.value = false
        }
    }

    private suspend fun evaluate(info: UpdateInfo, honourSnooze: Boolean): Boolean {
        if (!UpdateRules.isNewer(info, installedCode, Build.VERSION.SDK_INT)) {
            if (_ui.value is UpdateUi.Available || _ui.value is UpdateUi.Ready) _ui.value = UpdateUi.None
            return false
        }
        val file = apkFile(info)
        val ready = withContext(Dispatchers.IO) { file.exists() && ApkVerifier.isOurs(context, file) }
        if (_ui.value is UpdateUi.Downloading) return true
        if (ready) {
            _ui.value = UpdateUi.Ready(info, file)
            return true
        }
        val p = settings.current()
        if (honourSnooze && UpdateRules.isSnoozed(info, p.snoozedCode, p.snoozedUntil, clock())) return true
        _ui.value = UpdateUi.Available(info)
        return true
    }

    private fun apkFile(info: UpdateInfo) = File(dir, "Noteri-${info.versionCode}.apk")

    fun download() {
        val info = (_ui.value as? UpdateUi.Available)?.info ?: return
        _ui.value = UpdateUi.Downloading(info, null)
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
                                    _ui.value = UpdateUi.Downloading(info, done.toFloat() / total)
                                }
                            }
                        }
                    }
                    if (!isActive) { part.delete(); return@launch }
                    if (total > 0 && part.length() != total) error("size")
                } finally {
                    c.disconnect()
                }
                if (!part.renameTo(target) || !ApkVerifier.isOurs(context, target)) {
                    target.delete()
                    error("verify")
                }
                _ui.value = UpdateUi.Ready(info, target)
            } catch (_: Exception) {
                part.delete()
                if (isActive) _ui.value = UpdateUi.Available(info)
            }
        }
    }

    fun cancelDownload() {
        val info = (_ui.value as? UpdateUi.Downloading)?.info ?: return
        job?.cancel()
        _ui.value = UpdateUi.Available(info)
    }

    /** "Để sau": hide the dialog; a not-yet-downloaded version is snoozed for 24h. */
    fun later() {
        val s = _ui.value
        _ui.value = UpdateUi.None
        val info = (s as? UpdateUi.Available)?.info ?: return
        scope.launch { settings.snooze(info.versionCode, clock() + UpdateRules.SNOOZE_MS) }
    }

    fun dismissUpdated() { _ui.value = UpdateUi.None }

    fun showWhatsNew() {
        val u = _ui.value as? UpdateUi.Updated
        _ui.value = u?.info?.let { UpdateUi.WhatsNew(it) } ?: UpdateUi.None
    }

    /** "Cài ngay". Sends the user to the unknown-sources page first when needed and resumes in [onResume]. */
    fun install() {
        val file = (_ui.value as? UpdateUi.Ready)?.file ?: return
        if (!ApkInstaller.canInstall(context)) {
            pendingInstall = file
            ApkInstaller.openUnknownSourcesSettings(context)
            return
        }
        try { ApkInstaller.install(context, file) } catch (_: Exception) { file.delete(); _ui.value = UpdateUi.None }
    }

    fun onResume() {
        val f = pendingInstall ?: return
        if (ApkInstaller.canInstall(context)) {
            pendingInstall = null
            try { ApkInstaller.install(context, f) } catch (_: Exception) { f.delete(); _ui.value = UpdateUi.None }
        }
    }

    enum class CheckResult { Available, UpToDate, Failed }
}
