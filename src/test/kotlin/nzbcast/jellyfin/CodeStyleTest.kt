package nzbcast.jellyfin

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class CodeStyleTest {
    @Test
    fun `a when branch keeps its arrow on the line of its last condition`() {
        val sources = File("src").walk().filter { it.extension == "kt" }.toList()

        assertEquals(true, sources.isNotEmpty(), "no sources found from ${File("").absolutePath}")

        val loneArrows = sources.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                "$file:${index + 1}".takeIf { line.trimStart().startsWith("->") }
            }
        }

        assertEquals(emptyList(), loneArrows)
    }
}
