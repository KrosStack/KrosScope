package io.github.krosstack.kscope.benchmark.workspace

import io.github.krosstack.kscope.model.DirectoryLinks
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorkspaceOutputsTest {
    @TempDir
    lateinit var base: Path

    private val text = "text"

    @Test
    fun `the entries of a written jar carry a fixed time`() {
        val root = Files.createDirectories(base.resolve("scratch"))
        val jar = BuildOutput("lib/a.jar", "jar", entries = listOf("p/A.class"))

        WorkspaceOutputs.write(root, BuildOutputs(listOf(jar)))

        ZipFile(root.resolve("lib/a.jar").toFile()).use { written ->
            assertEquals(LocalDateTime.of(1980, 1, 1, 0, 0), written.getEntry("p/A.class").timeLocal)
        }
    }

    @Test
    fun `an output with an absolute path is refused and leaves the file alone`() {
        val root = Files.createDirectories(base.resolve("scratch"))
        val outside = Files.writeString(base.resolve("outside.txt"), "precious")

        assertFailsWith<IllegalArgumentException> {
            WorkspaceOutputs.write(root, BuildOutputs(listOf(BuildOutput(outside.toString(), text, text = "changed"))))
        }

        assertEquals("precious", Files.readString(outside))
    }

    @Test
    fun `an output that climbs out of the root is refused and leaves the file alone`() {
        val root = Files.createDirectories(base.resolve("scratch"))
        val outside = Files.writeString(base.resolve("outside.txt"), "precious")

        assertFailsWith<IllegalArgumentException> {
            WorkspaceOutputs.write(root, BuildOutputs(listOf(BuildOutput("../outside.txt", text, text = "changed"))))
        }

        assertEquals("precious", Files.readString(outside))
    }

    @Test
    fun `an output that is a hard link to a file outside is replaced and leaves that file alone`() {
        val root = Files.createDirectories(base.resolve("scratch"))
        val outside = Files.writeString(base.resolve("outside.txt"), "precious")
        Files.createLink(Files.createDirectories(root.resolve("a")).resolve("b.txt"), outside)

        WorkspaceOutputs.write(root, BuildOutputs(listOf(BuildOutput("a/b.txt", text, text = "changed"))))

        assertEquals("precious", Files.readString(outside))
        assertEquals("changed", Files.readString(root.resolve("a/b.txt")))
    }

    @Test
    fun `an output below a directory that links outside is refused and creates nothing there`() {
        val root = Files.createDirectories(base.resolve("scratch"))
        val outside = Files.createDirectories(base.resolve("outside"))
        assumeTrue(DirectoryLinks.create(root.resolve("link"), outside))

        assertFailsWith<IllegalArgumentException> {
            WorkspaceOutputs.write(root, BuildOutputs(listOf(BuildOutput("link/new/sub/file.txt", text, text = "x"))))
        }

        assertFalse(Files.exists(outside.resolve("new")))
    }

    @Test
    fun `an output below the root is written`() {
        val root = Files.createDirectories(base.resolve("scratch"))

        WorkspaceOutputs.write(root, BuildOutputs(listOf(BuildOutput("a/b.txt", text, text = "hello"))))

        assertTrue(Files.isRegularFile(root.resolve("a/b.txt")))
        assertEquals("hello", Files.readString(root.resolve("a/b.txt")))
    }
}
