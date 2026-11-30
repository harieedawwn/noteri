package vn.noteri.core.data.files

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * `pages/<n>.ink` format, little-endian-free (Java DataStream, big-endian):
 * magic "NINK", version u8, stroke count i32, then per stroke: id i64, tool u8, argb i32, size f32, flags u8
 * (bit0 = stylus), point count i32, then count × [InkStroke.STRIDE] f32.
 * Our own format (not ink-storage) so files are readable without the native library and in JVM tests.
 */
object StrokeCodec {
    private const val MAGIC = 0x4E494E4B // "NINK"
    private const val VERSION = 1
    private const val MAX_POINTS = 1_000_000

    fun encode(page: PageInk): ByteArray {
        val bytes = ByteArrayOutputStream(64 + page.strokes.sumOf { 32 + it.points.size * 4 })
        DataOutputStream(bytes).use { o ->
            o.writeInt(MAGIC); o.writeByte(VERSION); o.writeInt(page.strokes.size)
            for (s in page.strokes) {
                o.writeLong(s.id); o.writeByte(s.tool.ordinal); o.writeInt(s.argb); o.writeFloat(s.size)
                o.writeByte(if (s.stylus) 1 else 0); o.writeInt(s.count)
                for (i in 0 until s.count * InkStroke.STRIDE) o.writeFloat(s.points[i])
            }
        }
        return bytes.toByteArray()
    }

    /** Throws [IOException] on a corrupt or newer file; callers keep the file untouched in that case. */
    fun decode(data: ByteArray): PageInk {
        if (data.isEmpty()) return PageInk()
        DataInputStream(ByteArrayInputStream(data)).use { i ->
            if (i.readInt() != MAGIC) throw IOException("not an ink page")
            val v = i.readUnsignedByte()
            if (v > VERSION) throw IOException("ink page v$v is newer than this app")
            val n = i.readInt()
            if (n < 0) throw IOException("bad stroke count")
            val out = ArrayList<InkStroke>(n)
            repeat(n) {
                val id = i.readLong()
                val tool = InkTool.entries.getOrElse(i.readUnsignedByte()) { InkTool.PEN }
                val argb = i.readInt(); val size = i.readFloat(); val flags = i.readUnsignedByte()
                val count = i.readInt()
                if (count !in 0..MAX_POINTS) throw IOException("bad point count")
                val pts = FloatArray(count * InkStroke.STRIDE) { i.readFloat() }
                out += InkStroke(id, tool, argb, size, pts, stylus = flags and 1 == 1)
            }
            return PageInk(out)
        }
    }
}
