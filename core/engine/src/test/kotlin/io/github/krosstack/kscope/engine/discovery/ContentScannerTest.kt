package io.github.krosstack.kscope.engine.discovery

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ContentScannerTest {
    @Test
    fun `binary content keeps its hash and size but has no lines`(@TempDir directory: Path) {
        val file = directory.resolve("image.bin")
        Files.write(file, byteArrayOf(0, 10, 65, 10))

        val result = assertIs<ContentResult.Read>(ContentScanner.scan(file)).content

        assertEquals("86199e5ce3fbd53c4ffe116b180d3e579291d9aa2bcdd5226faf3b09e0d19958", result.hash.value)
        assertEquals(4L, result.sizeBytes)
        assertEquals(0, result.lineCount)
    }

    @Test
    fun `text line counts include an unterminated last line`(@TempDir directory: Path) {
        val file = directory.resolve("text")
        Files.writeString(file, "one\ntwo\nthree")

        val result = assertIs<ContentResult.Read>(ContentScanner.scan(file)).content

        assertEquals(13L, result.sizeBytes)
        assertEquals(3, result.lineCount)
    }
}
