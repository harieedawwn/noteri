package vn.noteri.feature.onboarding

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons

/** One row of the permissions screen. Runtime items go through one RequestMultiplePermissions call. */
enum class PermissionItem(
    @StringRes val title: Int,
    @StringRes val reason: Int,
    val icon: ImageVector,
    val runtime: List<String>,
    val special: Boolean = false,
) {
    Notifications(R.string.perm_notifications, R.string.perm_notifications_why, NoteriIcons.Bell,
        if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()),
    Calendar(R.string.perm_calendar, R.string.perm_calendar_why, NoteriIcons.Calendar,
        listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)),
    Audio(R.string.perm_audio, R.string.perm_audio_why, NoteriIcons.Mic, listOf(Manifest.permission.RECORD_AUDIO)),
    Camera(R.string.perm_camera, R.string.perm_camera_why, NoteriIcons.Image, listOf(Manifest.permission.CAMERA)),
    ExactAlarm(R.string.perm_alarm, R.string.perm_alarm_why, NoteriIcons.Bell, emptyList(), special = true),
    Install(R.string.perm_install, R.string.perm_install_why, NoteriIcons.Gear, emptyList(), special = true);

    fun granted(context: Context): Boolean = when {
        this == ExactAlarm -> Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        this == Install -> context.packageManager.canRequestPackageInstalls()
        else -> runtime.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    /** Intent of the system page for special-access items (null for runtime items). */
    fun settingsIntent(context: Context): Intent? = when (this) {
        ExactAlarm -> if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")) else null
        Install -> Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        else -> null
    }

    companion object {
        fun runtimeToRequest(context: Context): Array<String> =
            entries.filter { !it.special && !it.granted(context) }.flatMap { it.runtime }.toTypedArray()
    }
}
