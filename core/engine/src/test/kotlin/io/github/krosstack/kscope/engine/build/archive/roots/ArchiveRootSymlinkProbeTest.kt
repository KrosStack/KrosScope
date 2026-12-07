package io.github.krosstack.kscope.engine.build.archive.roots

import io.github.krosstack.kscope.engine.build.archive.JarFixtures
import io.github.krosstack.kscope.engine.build.archive.JvmLibraryWorkspace
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class ArchiveRootSymlinkProbeTest {
    @Test
    fun `a file tree whose root is a directory symlink emits no dependency`() {
        JvmLibraryWorkspace().use { workspace ->
            val shared = workspace.base.resolve("shared")
            JarFixtures.write(shared.resolve("text-1.0.0.jar"))
            val libs = workspace.base.resolve("application/client/libs")
            Files.createDirectories(libs.parent)
            val created = runCatching { Files.createSymbolicLink(libs, shared) }.isSuccess
            assumeTrue(created, "this file system cannot create symbolic links")
            workspace.draft.dependsOnFile(workspace.client, "client/libs/")

            assertEquals(emptyList(), workspace.links().relationships)
        }
    }
}
