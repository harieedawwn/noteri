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
        val a = archive.signingInfo?.apkContentsSigners?.map { it.toByteArray() } ?: return false
        val b = installed.signingInfo?.apkContentsSigners?.map { it.toByteArray() } ?: return false
        return sameSigners(a, b)
    }

    /** Compares certificates by SHA-256 (a 32-bit hashCode can collide). Both lists must be non-empty and equal as sets. */
    fun sameSigners(a: List<ByteArray>, b: List<ByteArray>): Boolean {
        fun digests(l: List<ByteArray>) = l.map { java.security.MessageDigest.getInstance("SHA-256").digest(it).joinToString("") { x -> "%02x".format(x) } }.toSet()
        val da = digests(a)
        return da.isNotEmpty() && da == digests(b)
    }
}
