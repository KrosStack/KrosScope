package io.github.krosstack.kscope.service.wiring

import io.github.krosstack.kscope.context.TokenCountKey
import io.github.krosstack.kscope.model.ContentHash
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.model.context.ContextRendering
import io.github.krosstack.kscope.model.context.TokenCount
import io.github.krosstack.kscope.model.context.TokenizerId
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class TokenCountStagingTest {
    private fun key(hash: String) = TokenCountKey(
        ContentHash(hash),
        TextRange(1, 1, 3, 2),
        ContextRendering.FILE,
        TokenizerId("o200k_base"),
        "d",
    )

    @Test
    fun `a flush leaves the staging file of another writer alone`(@TempDir directory: Path) {
        val file = directory.resolve("token-counts.bin")
        val other = directory.resolve("token-counts.bin.tmp")
        Files.writeString(other, "staging of another writer")

        TokenCountFile(file).apply {
            remember(key("aa"), TokenCount(7))
            flush()
        }

        assertEquals("staging of another writer", Files.readString(other))
        assertEquals(TokenCount(7), TokenCountFile(file).recall(key("aa")))
    }
}
