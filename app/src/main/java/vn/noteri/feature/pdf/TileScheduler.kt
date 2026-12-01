package vn.noteri.feature.pdf

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Runs at most [maxRunning] render jobs, always the first still-wanted keys of the priority list given to [want].
 * A key that drops out of the list (scrolled away) has its job cancelled. Call from one thread (the main thread);
 * [run] itself may switch dispatchers.
 */
class TileScheduler<K : Any>(
    private val scope: CoroutineScope,
    private val maxRunning: Int,
    private val isDone: (K) -> Boolean,
    private val run: suspend (K) -> Unit,
) {
    private var wanted: List<K> = emptyList()
    private val running = LinkedHashMap<K, Job>()

    val runningCount get() = running.size
    fun isRunning(k: K) = running.containsKey(k)

    /** [keys] in priority order, highest first. Replaces the previous wish list. */
    fun want(keys: List<K>) {
        wanted = keys
        val set = keys.toHashSet()
        val it = running.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.key !in set) { e.value.cancel(); it.remove() }
        }
        pump()
    }

    fun cancelAll() = want(emptyList())

    private fun pump() {
        for (k in wanted) {
            if (running.size >= maxRunning) return
            if (running.containsKey(k) || isDone(k)) continue
            val job = scope.launch { run(k) }
            running[k] = job
            job.invokeOnCompletion {
                // Runs on the thread that completed the job; hop back through the scope so `running` stays single-threaded.
                scope.launch { if (running[k] === job) { running.remove(k); pump() } }
            }
        }
    }
}
