package vn.noteri.feature.settings

import android.content.Context
import android.os.Build

/** Plain-text report the "Gửi báo lỗi" row copies. Contains no document content or personal data. */
object Diagnostics {
    fun text(context: Context, version: String, prefs: AppPrefs): String = buildString {
        appendLine("Noteri $version")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        val dm = context.resources.displayMetrics
        appendLine("Màn hình ${dm.widthPixels}x${dm.heightPixels} @${dm.densityDpi}dpi · chữ ${context.resources.configuration.fontScale}x")
        appendLine("Chủ đề ${prefs.theme} · giảm hiệu ứng ${prefs.reduceEffects} · chế độ ${prefs.mode} · bảng màu ${prefs.palette}")
        appendLine("Mã cập nhật đã thấy ${prefs.lastSeenCode}")
    }.trim()
}
