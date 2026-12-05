package io.github.krosstack.kscope.engine.discovery.index

import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.discovery.FileLister
import io.github.krosstack.kscope.engine.discovery.GitAccess
import io.github.krosstack.kscope.engine.structure.TestGit
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.FileSystems
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class IndexDirectoryCaseProbeTest {
    @Test
    fun `case sensitive listings keep a directory distinct from the index`() {
        TestWorkspace().use { workspace ->
            val archive = workspace.root.resolveSibling("case-sensitive.zip")
            FileSystems.newFileSystem(archive, mapOf("create" to "true")).use { fileSystem ->
                val root = fileSystem.getPath("/")
                val source = Files.createDirectory(root.resolve("Cache"))
                val index = Files.createDirectory(root.resolve("cache"))
                Files.writeString(source.resolve("Source.kt"), "class Source\n")
                Files.writeString(index.resolve("Hidden.kt"), "class Hidden\n")
                assertFalse(Files.isSameFile(source, index))

                val listing = FileLister(root, index, GitAccess.NotARepository).list()

                assertEquals(listOf("Cache/Source.kt"), listing.paths)
            }
        }
    }

    @Test
    fun `a tracked directory distinct from the index only by case is indexed`() {
        assumeTrue(TestGit.available())
        TestWorkspace().use { workspace ->
            workspace.write("Cache/Source.kt", "class Source\n")
            val index = workspace.root.resolve("cache")
            assumeTrue(!Files.exists(index), "this file system ignores directory name case")
            Files.createDirectories(index)
            workspace.write("cache/Hidden.kt", "class Hidden\n")
            TestGit.output(workspace.root, "init", "-q")
            TestGit.output(workspace.root, "add", "-A")
            ScanEngine(coreRegistry(), WorkspaceConfig(workspace.root, index)).use { engine ->
                engine.update()

                assertEquals(listOf("Cache/Source.kt"), engine.graph().artifacts().map { it.ref.path.value })
            }
        }
    }
}
