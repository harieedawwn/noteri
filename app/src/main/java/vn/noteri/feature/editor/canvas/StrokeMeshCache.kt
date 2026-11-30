package vn.noteri.feature.editor.canvas

import vn.noteri.core.model.InkStroke

/**
 * Tessellated geometry per stroke, keyed by stroke id and identity (a stroke is immutable; an edited stroke is a
 * new object). Building a mesh is the expensive part of drawing, so each stroke is built once and reused for
 * every redraw, zoom bucket and thumbnail. [builds] counts tessellations (asserted in tests).
 */
class StrokeMeshCache<T : Any>(private val maxEntries: Int = 20_000, private val build: (InkStroke) -> T) {
    private class Entry<T>(val stroke: InkStroke, val mesh: T)
    private val map = LinkedHashMap<Long, Entry<T>>(256, 0.75f, true)

    var builds = 0L; private set

    @Synchronized
    fun get(stroke: InkStroke): T {
        val e = map[stroke.id]
        if (e != null && e.stroke === stroke) return e.mesh
        val mesh = build(stroke)
        builds++
        map[stroke.id] = Entry(stroke, mesh)
        if (map.size > maxEntries) map.remove(map.keys.first())
        return mesh
    }

    /** Stores a mesh built elsewhere (the finished wet stroke from Ink) so it is not tessellated again. */
    @Synchronized
    fun put(stroke: InkStroke, mesh: T) { map[stroke.id] = Entry(stroke, mesh) }

    @Synchronized fun clear() = map.clear()
    @Synchronized fun size() = map.size
}
