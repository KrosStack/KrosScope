package io.github.krosstack.kscope.spi

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class WorkspaceFilesTest {
    @TempDir
    lateinit var root: Path

    private val ref = ArtifactRef(RepositoryId("repo"), RepoPath("source"))
    private val files = object : WorkspaceFiles {
        override fun read(ref: ArtifactRef): ByteArray = error("Unbounded read")
        override fun absolutePath(ref: ArtifactRef): Path = root.resolve(ref.path.value)
    }

    @Test
    fun `prefix reads stop at their byte bound and accept exact length files`() {
        val bytes = ByteArray(100) { it.toByte() }
        Files.write(root.resolve(ref.path.value), bytes)

        assertContentEquals(bytes.copyOf(10), files.readPrefix(ref, 10))
        assertContentEquals(bytes, files.readPrefix(ref, bytes.size))
        assertContentEquals(bytes, files.readPrefix(ref, bytes.size + 1))
        assertEquals(0, files.readPrefix(ref, 0).size)
    }

    @Test
    fun `prefix reads preserve path access checks and unreadable failures`() {
        val confined = object : WorkspaceFiles {
            override fun read(ref: ArtifactRef): ByteArray = error("Unbounded read")
            override fun absolutePath(ref: ArtifactRef): Path = throw IOException("outside repository")
        }

        val refused = assertFailsWith<IOException> { confined.readPrefix(ref, 10) }
        assertFailsWith<IOException> { files.readPrefix(ref, 10) }
        assertEquals("outside repository", refused.message)
    }

    @Test
    fun `prefix reads reject negative limits`() {
        val failure = assertFailsWith<IllegalArgumentException> { files.readPrefix(ref, -1) }

        assertEquals("The byte limit must be nonnegative", failure.message)
    }
}
