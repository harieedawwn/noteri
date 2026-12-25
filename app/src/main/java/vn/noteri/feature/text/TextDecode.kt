package vn.noteri.feature.text

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer

/** Bytes of a .md/.txt file → text with `\n` line ends. Null when it is not text. */
object TextDecode {
    fun decode(b: ByteArray): String? {
        val raw = when {
            starts(b, 0xEF, 0xBB, 0xBF) -> String(b, 3, b.size - 3, Charsets.UTF_8)
            starts(b, 0xFF, 0xFE) -> String(b, 2, b.size - 2, Charsets.UTF_16LE)
            starts(b, 0xFE, 0xFF) -> String(b, 2, b.size - 2, Charsets.UTF_16BE)
            else -> withoutBom(b) ?: return null
        }
        return raw.replace("\r\n", "\n").replace('\r', '\n')
    }

    private fun withoutBom(b: ByteArray): String? {
        if (b.any { it == 0.toByte() }) {
            // Text saved as UTF-16 without a BOM: Latin letters leave a zero in every second byte.
            val pairs = b.size / 2
            if (b.size % 2 != 0) return null
            val even = (0 until pairs).count { b[it * 2] == 0.toByte() }; val odd = (0 until pairs).count { b[it * 2 + 1] == 0.toByte() }
            return when {
                odd > pairs * ZERO_SHARE && even == 0 -> String(b, Charsets.UTF_16LE)
                even > pairs * ZERO_SHARE && odd == 0 -> String(b, Charsets.UTF_16BE)
                else -> null
            }
        }
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(b)).toString()
        } catch (e: CharacterCodingException) {
            // UTF-8 with a damaged or cut-off character: keep the good text, only the broken spot shows a mark.
            val loose = String(b, Charsets.UTF_8)
            val bad = loose.count { it == '\uFFFD' }
            if (loose.count { it.code > 127 } - bad > bad) return loose
            if (b.count { it in 1..8 || it in 14..31 } > b.size * CONTROL_SHARE) return null
            // Windows-1258 stores tone marks as separate characters; NFC puts "ê" + acute back together as "ế".
            Normalizer.normalize(String(b, Charset.forName("windows-1258")), Normalizer.Form.NFC)
        }
    }

    private fun starts(b: ByteArray, vararg head: Int) = b.size >= head.size && head.indices.all { b[it] == head[it].toByte() }

    private const val ZERO_SHARE = 0.3
    private const val CONTROL_SHARE = 0.02
}
