package io.github.krosstack.kscope.analyzer.gradle.workspace

import io.github.krosstack.kscope.model.DirectoryLinks
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class WorkspaceDiskTest {
    @TempDir
    lateinit var base: Path

    private fun workspaceLinkingOutside(): WorkspaceDisk {
        val workspace = Files.createDirectories(base.resolve("workspace"))
        val outside = Files.createDirectories(base.resolve("outside"))
        Files.writeString(outside.resolve("gradle.properties"), "repoPassword=secret")
        assumeTrue(DirectoryLinks.create(workspace.resolve("module"), outside))
        return WorkspaceDisk(workspace)
    }

    @Test
    fun `a file below a directory that links outside the workspace is not read`() {
        val disk = workspaceLinkingOutside()

        assertFalse(disk.isFile("module/gradle.properties"))
        assertNull(disk.readText("module/gradle.properties"))
    }

    @Test
    fun `a directory that links outside the workspace has no children`() {
        val disk = workspaceLinkingOutside()

        assertEquals(emptyList(), disk.children("module"))
        assertFalse(disk.isDirectory("module"))
    }

    @Test
    fun `a file below a directory that links inside the workspace is read`() {
        val workspace = Files.createDirectories(base.resolve("workspace"))
        val real = Files.createDirectories(workspace.resolve("real"))
        Files.writeString(real.resolve("gradle.properties"), "version=1")
        assumeTrue(DirectoryLinks.create(workspace.resolve("alias"), real))

        assertEquals("version=1", WorkspaceDisk(workspace).readText("alias/gradle.properties"))
    }

    private fun workspaceWith(path: String): WorkspaceDisk {
        val workspace = Files.createDirectories(base.resolve("workspace"))
        val target = workspace.resolve(path)
        Files.createDirectories(target.parent)
        Files.writeString(target, "x")
        return WorkspaceDisk(workspace)
    }

    @Test
    fun `a directory below an ancestor of another case has no children`() {
        assertEquals(emptyList(), workspaceWith("app/SRC/main/proto/a.proto").children("app/src/main"))
    }

    @Test
    fun `a directory whose every segment matches exactly lists its children`() {
        assertEquals(listOf("proto"), workspaceWith("app/src/main/proto/a.proto").children("app/src/main"))
    }
}
