package vn.noteri.feature.pdf

/**
 * LRU cache bounded by bytes, not by entry count: a 1 MB tile and a 7 MB page bitmap must not count the same.
 * Not thread-safe; the PDF backdrop only touches it on the main thread. [onEvict] runs for every removed entry.
 */
class BytesLru<K : Any, V : Any>(
    private val maxBytes: Long,
    private val sizeOf: (V) -> Int,
    private val onEvict: (K, V) -> Unit = { _, _ -> },
) {
    private val map = LinkedHashMap<K, V>(16, 0.75f, true)
    var bytes = 0L; private set
    val size get() = map.size

    operator fun get(key: K): V? = map[key]
    fun contains(key: K) = map.containsKey(key)
    fun keys(): List<K> = map.keys.toList()

    /** Inserts [value] (replacing any old one) and evicts least recently used entries until under budget. */
    fun put(key: K, value: V) {
        map.put(key, value)?.let { bytes -= sizeOf(it); onEvict(key, it) }
        bytes += sizeOf(value)
        trim()
    }

    fun remove(key: K) { map.remove(key)?.let { bytes -= sizeOf(it); onEvict(key, it) } }

    fun clear() { for (k in keys()) remove(k) }

    private fun trim() {
        // The newest entry always stays, even if it alone is over budget.
        while (bytes > maxBytes && map.size > 1) {
            val eldest = map.entries.iterator().next()
            map.remove(eldest.key)
            bytes -= sizeOf(eldest.value)
            onEvict(eldest.key, eldest.value)
        }
    }
}
