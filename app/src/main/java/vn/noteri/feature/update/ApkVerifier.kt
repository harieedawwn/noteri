package vn.noteri.feature.update

import android.content.Context
import android.content.pm.PackageManager
import java.io.File

/** Checks that a downloaded APK is really ours: same package name and same signing certificate. */
object ApkVerifier {
    @Suppress("DEPRECATION")
    fun isOurs(context: Context, file: File): Boolean {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archive = pm.getPackageArchiveInfo(file.path, flags) ?: return false
        if (archive.packageName != context.packageName) return false
        val installed = pm.getPackageInfo(context.packageName, flags)
        val a = archive.signingInfo?.apkContentsSigners?.map { it.toByteArray().contentHashCode() }?.toSet() ?: return false
        val b = installed.signingInfo?.apkContentsSigners?.map { it.toByteArray().contentHashCode() }?.toSet() ?: return false
        return a.isNotEmpty() && a == b
    }
}
