package io.github.krosstack.kscope.semantic.store

import io.github.krosstack.kscope.model.DirectoryLinks
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GenerationStoreLinkTest {
    @TempDir
    lateinit var base: Path

    @Test
    fun `rebuild removes a lease directory that links outside the index without emptying its target`() {
        val index = Files.createDirectories(base.resolve("index"))
        val outside = Files.createDirectories(base.resolve("outside"))
        val precious = Files.writeString(outside.resolve("precious.txt"), "keep")
        assumeTrue(DirectoryLinks.create(index.resolve("embeddings-leases"), outside))

        GenerationStore(index).rebuild()

        assertTrue(Files.exists(precious))
        assertFalse(Files.exists(index.resolve("embeddings-leases")))
    }
}
