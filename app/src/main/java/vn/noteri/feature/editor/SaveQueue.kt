package vn.noteri.feature.editor

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs page writes one at a time, in the order they were queued. Autosave, pause, stop and onCleared each take a
 * snapshot of the dirty pages and write it from their own coroutine; without this a slow older write could finish
 * after a newer one and put old ink back on disk. [Mutex] is fair (first come, first served) and writers queue on
 * the main dispatcher in snapshot order, so the newest snapshot is always written last.
 */
class SaveQueue {
    private val lock = Mutex()
    suspend fun <T> run(write: suspend () -> T): T = lock.withLock { write() }
}
