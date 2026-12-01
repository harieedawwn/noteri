package vn.noteri.feature.editor.objects

/**
 * "Sắp xếp tự động": tidy tree. Each root keeps its position; descendants fan out to the right (or left when the
 * branch already sits left of its parent), children stacked vertically with the parent centred on them. Pure
 * math on [Item]s so it is unit-tested.
 */
object MindMapLayout {
    class Item(val id: Long, val parentId: Long, val x: Float, val y: Float, val w: Float, val h: Float) {
        val cx get() = x + w / 2
        val cy get() = y + h / 2
    }

    class Pos(val x: Float, val y: Float)

    const val H_GAP = 44f
    const val V_GAP = 12f
    const val TREE_GAP = 28f

    /** New top-left for every item whose position changes (all of them, keyed by id). */
    fun layout(items: List<Item>, hGap: Float = H_GAP, vGap: Float = V_GAP): Map<Long, Pos> {
        val byId = items.associateBy { it.id }
        val kids = HashMap<Long, MutableList<Item>>()
        val roots = ArrayList<Item>()
        for (it in items) {
            if (it.parentId != 0L && it.parentId != it.id && byId.containsKey(it.parentId)) kids.getOrPut(it.parentId) { ArrayList() }.add(it)
            else roots += it
        }
        for (list in kids.values) list.sortBy { it.cy }
        val out = LinkedHashMap<Long, Pos>()
        val height = HashMap<Long, Float>()
        val visiting = HashSet<Long>()

        fun subtreeH(n: Item): Float {
            height[n.id]?.let { return it }
            if (!visiting.add(n.id)) return n.h
            val c = kids[n.id].orEmpty()
            val h = if (c.isEmpty()) n.h else maxOf(n.h, c.sumOf { subtreeH(it).toDouble() }.toFloat() + vGap * (c.size - 1))
            height[n.id] = h
            return h
        }

        // Places [n] with its centre line at [cy]; direction +1 = right of the parent, −1 = left.
        fun place(n: Item, x: Float, cy: Float, dir: Int, placed: HashSet<Long>) {
            if (!placed.add(n.id)) return
            out[n.id] = Pos(x, cy - n.h / 2)
            val c = kids[n.id].orEmpty()
            if (c.isEmpty()) return
            val total = c.sumOf { subtreeH(it).toDouble() }.toFloat() + vGap * (c.size - 1)
            var top = cy - total / 2
            for (k in c) {
                val sh = subtreeH(k)
                val kx = if (dir >= 0) x + n.w + hGap else x - hGap - k.w
                place(k, kx, top + sh / 2, dir, placed)
                top += sh + vGap
            }
        }

        var floor = -Float.MAX_VALUE
        for (r in roots.sortedBy { it.cy }) {
            // Mixed branches: children of a root sit on the side they already are on (default right).
            val placed = HashSet<Long>()
            val top0 = r.cy - subtreeH(r) / 2
            val shift = if (top0 < floor) floor - top0 else 0f
            var dir = rootDirection(r, kids[r.id].orEmpty())
            // Never fan out past the page's left edge (x = 0).
            if (dir < 0 && r.x - hGap - (kids[r.id].orEmpty().maxOfOrNull { it.w } ?: 0f) < 0f) dir = 1
            place(r, r.x, r.cy + shift, dir, placed)
            floor = r.cy + shift + subtreeH(r) / 2 + TREE_GAP
        }
        return out
    }

    private fun rootDirection(r: Item, children: List<Item>): Int {
        if (children.isEmpty()) return 1
        val left = children.count { it.cx < r.cx }
        return if (left > children.size - left) -1 else 1
    }
}
