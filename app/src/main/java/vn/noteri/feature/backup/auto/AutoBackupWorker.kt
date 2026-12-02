package vn.noteri.feature.backup.auto

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import vn.noteri.App

/** Weekly job: one backup into the chosen folder; a failure is shown on the Sao lưu tile and retried next week. */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as? App)?.container ?: return Result.success()
        c.autoBackup.runNow()
        return Result.success()
    }
}
