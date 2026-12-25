package vn.noteri.core.model

import androidx.compose.runtime.Immutable
import java.net.URLDecoder
import java.net.URLEncoder

/** One "Kiểu cầm": the offset calibrated for it in each screen rotation (0..3 = Surface.ROTATION_*). [name] "" = the default name. */
@Immutable
data class PenGrip(val name: String = "", val byRotation: Map<Int, PenOffset> = emptyMap())

/** The saved grips of one input type (stylus or finger) and the one in use. */
@Immutable
data class PenGrips(val active: Int = 0, val grips: List<PenGrip> = List(COUNT) { PenGrip() }) {
    fun own(rotation: Int): PenOffset? = grips[active].byRotation[rotation]

    /**
     * Offset in effect. Without a calibration of its own: the first grip calibrated in this rotation; else only the
     * translation of another rotation, turned into this frame ([w]×[h] = the window in [rotation]).
     */
    fun offsetFor(rotation: Int, w: Float, h: Float): PenOffset {
        own(rotation)?.let { return it }
        for (g in grips) g.byRotation[rotation]?.let { return it }
        for (g in listOf(grips[active]) + grips) for ((from, o) in g.byRotation) {
            if (o.isIdentity) continue
            val turned = ((rotation - from) and 1) == 1
            val cx = (if (turned) h else w) / 2; val cy = (if (turned) w else h) / 2
            var x = o.shiftX(cx, cy); var y = o.shiftY(cx, cy)
            // One 90° step of Surface.ROTATION_*: a right-pointing vector points up in the next frame.
            repeat((rotation - from) and 3) { val t = x; x = y; y = -t }
            return PenOffset(c = x, f = y, enabled = true)
        }
        return PenOffset.Identity
    }

    fun with(rotation: Int, o: PenOffset) = edit(active) { it.copy(byRotation = it.byRotation + (rotation to o)) }
    fun renamed(i: Int, name: String) = edit(i) { it.copy(name = name.trim()) }
    fun use(i: Int) = copy(active = i.coerceIn(0, COUNT - 1))
    private fun edit(i: Int, f: (PenGrip) -> PenGrip) = copy(grips = grips.mapIndexed { n, g -> if (n == i) f(g) else g })

    fun encode(): String = "$active" + grips.joinToString("") { g ->
        "|" + URLEncoder.encode(g.name, "UTF-8") + g.byRotation.entries.joinToString("") { (r, o) -> "/$r=${encode(o)}" }
    }

    companion object {
        const val COUNT = 3

        fun parse(s: String?): PenGrips? {
            val parts = s?.split('|') ?: return null
            val active = parts[0].toIntOrNull() ?: return null
            val grips = parts.drop(1).take(COUNT).map { g ->
                val f = g.split('/')
                PenGrip(runCatching { URLDecoder.decode(f[0], "UTF-8") }.getOrDefault(""), f.drop(1).mapNotNull { e ->
                    val r = e.substringBefore('=').toIntOrNull()?.takeIf { it in 0..3 } ?: return@mapNotNull null
                    decode(e.substringAfter('='))?.let { r to it }
                }.toMap())
            }
            return PenGrips(active.coerceIn(0, COUNT - 1), grips + List(COUNT - grips.size) { PenGrip() })
        }

        private fun encode(o: PenOffset): String {
            val t = o.tilt?.let { listOf(it.ka, it.kb, it.h0x, it.h0y, it.pxPerMm, flag(it.on)) }.orEmpty()
            return (o.toFloats().toList() + flag(o.enabled) + t).joinToString(",")
        }

        private fun decode(s: String): PenOffset? {
            val v = s.split(',').map { it.toFloatOrNull() ?: return null }
            if (v.size < 7) return null
            val tilt = if (v.size < 13) null else TiltTerm(v[7], v[8], v[9], v[10], v[11], v[12] != 0f)
            return PenOffset(v[0], v[1], v[2], v[3], v[4], v[5], v[6] != 0f, tilt)
        }

        private fun flag(b: Boolean) = if (b) 1f else 0f
    }
}
