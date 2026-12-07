package io.github.krosstack.kscope.service.wiring

import io.github.krosstack.kscope.context.TokenCountKey
import io.github.krosstack.kscope.model.ContentHash
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.model.context.ContextRendering
import io.github.krosstack.kscope.model.context.TokenCount
import io.github.krosstack.kscope.model.context.TokenizerId
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class TokenCountFileLinkTest {
    @TempDir
    lateinit var directory: Path

    private val key =
        TokenCountKey(ContentHash("aa"), TextRange(1, 1, 3, 2), ContextRendering.FILE, TokenizerId("o200k_base"), "d")

    @Test
    fun `a flush does not write through a link left in place of the temporary file`() {
        val outside = Files.writeString(directory.resolve("outside.txt"), "precious")
        assumeTrue(linkFile(directory.resolve("token-counts.bin.tmp"), outside))
        val file = directory.resolve("token-counts.bin")

        TokenCountFile(file).apply {
            remember(key, TokenCount(7))
            flush()
        }

        assertEquals("precious", Files.readString(outside))
        assertEquals(TokenCount(7), TokenCountFile(file).recall(key))
    }

    private fun linkFile(link: Path, target: Path): Boolean = try {
        Files.createSymbolicLink(link, target)
        true
    } catch (_: IOException) {
        hardLink(link, target)
    } catch (_: UnsupportedOperationException) {
        hardLink(link, target)
    }

    private fun hardLink(link: Path, target: Path): Boolean = try {
        Files.createLink(link, target)
        true
    } catch (_: IOException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    }
}
