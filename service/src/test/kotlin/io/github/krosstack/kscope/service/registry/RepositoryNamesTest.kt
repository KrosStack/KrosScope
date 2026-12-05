package io.github.krosstack.kscope.service.registry

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

class RepositoryNamesTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `a generated name never starts with an underscore`() {
        val names = RepositoryNames(root, emptySet())

        assertTrue(RepositoryNames.isValid(names.unique("_shared")))
    }

    @Test
    fun `a generated name that needs a suffix still fits the length limit`() {
        val base = "a".repeat(LIMIT)
        Files.createDirectories(root.resolve(base))
        val names = RepositoryNames(root, emptySet())

        assertTrue(RepositoryNames.isValid(names.unique(base)))
    }

    private companion object {
        const val LIMIT = 100
    }
}
