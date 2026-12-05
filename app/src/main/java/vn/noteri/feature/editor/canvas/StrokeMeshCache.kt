package vn.noteri.feature.editor.canvas

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import vn.noteri.core.model.InkStroke

/**
 * Tessellated geometry per stroke, keyed by stroke id and identity (a stroke is immutable; an edited stroke is a
 * new object). Building a mesh is the expensive part of drawing, so each stroke is built once and reused for
 * every redraw, zoom bucket and thumbnail. [builds] counts tessellations (asserted in tests).
 *
 * Lock-free (QA §I.6.4): the main thread draws while tile workers build meshes, and a global lock made the main
 * thread wait for a worker's JNI tessellation. Two threads may rarely build the same new stroke at once; the
 * second result simply replaces the first. Over [maxEntries] arbitrary old entries are dropped (meshes rebuild).
 */
class StrokeMeshCache<T : Any>(private val maxEntries: Int = 20_000, private val build: (InkStroke) -> T) {
    private class Entry<T>(val stroke: InkStroke, val mesh: T)
    private val map = ConcurrentHashMap<Long, Entry<T>>(256)
    private val built = AtomicLong()

    val builds: Long get() = built.get()

    fun get(stroke: InkStroke): T {
        val e = map[stroke.id]
        if (e != null && e.stroke === stroke) return e.mesh
        val mesh = build(stroke)
        built.incrementAndGet()
        map[stroke.id] = Entry(stroke, mesh)
        if (map.size > maxEntries) trim()
        return mesh
    }

    /** Stores a mesh built elsewhere (the finished wet stroke from Ink) so it is not tessellated again. */
    fun put(stroke: InkStroke, mesh: T) { map[stroke.id] = Entry(stroke, mesh) }

    fun clear() = map.clear()
    fun size() = map.size

    private fun trim() {
        val it = map.keys.iterator()
        var drop = map.size - maxEntries * 3 / 4
        while (drop-- > 0 && it.hasNext()) { it.next(); it.remove() }
    }
}
