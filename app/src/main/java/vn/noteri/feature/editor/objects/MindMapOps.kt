package vn.noteri.feature.editor.objects

/** Pure helpers for editing a mind map: who may become whose parent, and the screen-independent handle geometry. */
object MindMapOps {
    /** Whether [child] may be re-attached under [parent]: not itself and not one of its own descendants (no loops). */
    fun canLink(nodes: List<MindNode>, child: Long, parent: Long): Boolean {
        if (child == parent) return false
        val byId = nodes.associateBy { it.id }
        if (!byId.containsKey(child) || !byId.containsKey(parent)) return false
        var cur = byId[parent]
        var guard = 0
        while (cur != null && cur.parentId != 0L && guard++ < MAX_DEPTH) {
            if (cur.parentId == child) return false
            cur = byId[cur.parentId]
        }
        return true
    }

    /** [child] re-attached under [parent] (it keeps its own line look), or null when that would break the tree. */
    fun link(nodes: List<MindNode>, child: Long, parent: Long): MindNode? {
        if (!canLink(nodes, child, parent)) return null
        val c = nodes.first { it.id == child }
        return if (c.parentId == parent) null else c.copy(parentId = parent)
    }

    /** Where the "+" button of a selected node sits: centred below it, [gap] page points under the bottom edge. */
    fun plusAt(n: MindNode, gap: Float, out: FloatArray) { out[0] = n.frame.cx; out[1] = n.frame.y + n.frame.h + gap }

    /** The link handle sits on the node's right edge, vertically centred. */
    fun linkAt(n: MindNode, out: FloatArray) { out[0] = n.frame.x + n.frame.w; out[1] = n.frame.cy }

    private const val MAX_DEPTH = 1000
}
