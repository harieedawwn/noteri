package vn.noteri.feature.recognize

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import vn.noteri.App

/** Recognises handwriting that changed since the last run. Does nothing unless the user turned it on. */
class RecognizeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as? App)?.container ?: return Result.success()
        if (c.settings.current().recognize != 1) return Result.success()
        if (!c.recognizer.modelReady()) return Result.success() // downloaded only after consent, from the switch
        c.recognition.indexer.run(keepGoing = { !isStopped })
        return Result.success()
    }
}
