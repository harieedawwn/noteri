package vn.noteri.feature.backup

import androidx.annotation.StringRes
import vn.noteri.R

/** Why a backup could not be read or restored. [res] is the Vietnamese message shown to the user. */
enum class BackupError(@StringRes val res: Int) {
    NotBackup(R.string.backup_err_not_backup),
    TooNew(R.string.backup_err_too_new),
    Truncated(R.string.backup_err_truncated),
    Invalid(R.string.backup_err_invalid),
    Incomplete(R.string.backup_err_incomplete),
    NoSpace(R.string.backup_err_no_space),
    Failed(R.string.backup_err_failed),
}

class BackupException(val error: BackupError, cause: Throwable? = null) : Exception(error.name, cause)

/** Thrown through the work loops when the user taps "Hủy". */
class BackupCancelled : Exception()

/** Progress callback: [fraction] 0..1 and a short [label]. [check] throws [BackupCancelled] when the user cancelled. */
interface BackupProgress {
    fun update(fraction: Float, label: String)
    fun check()

    object None : BackupProgress {
        override fun update(fraction: Float, label: String) = Unit
        override fun check() = Unit
    }
}
