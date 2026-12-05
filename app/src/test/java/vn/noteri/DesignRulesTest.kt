package vn.noteri

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** No hex colours, raw dp values or hard-coded animation durations outside core/design. */
class DesignRulesTest {
    private val root = File("src/main/java/vn/noteri")

    @Test fun noRawDesignValuesOutsideDesignPackage() {
        val bad = root.walkTopDown().filter { it.extension == "kt" && !it.invariantSeparatorsPath.contains("core/design") }
            .flatMap { f ->
                f.readLines().mapIndexedNotNull { i, line ->
                    val hit = Regex("""Color\(0x|\b\d+(\.\d+)?\.dp\b|tween\(\s*\d""").containsMatchIn(line)
                    if (hit) "${f.path}:${i + 1}: ${line.trim()}" else null
                }
            }.toList()
        assertTrue("Design rule violations:\n" + bad.joinToString("\n"), bad.isEmpty())
    }
}
