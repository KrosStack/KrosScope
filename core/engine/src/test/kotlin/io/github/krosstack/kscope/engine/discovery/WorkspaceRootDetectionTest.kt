package io.github.krosstack.kscope.engine.discovery

import io.github.krosstack.kscope.engine.TwoRepositoryWorkspace
import io.github.krosstack.kscope.engine.structure.TestGit
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorkspaceRootDetectionTest {
    @BeforeTest
    fun requireGit() = assumeTrue(TestGit.available())

    @Test
    fun `a root whose git cannot be asked is not reported as a work tree`() =
        TwoRepositoryWorkspace().use { workspace ->
            val broken = WorkspaceRepositories(
                workspace.root,
                workspace.indexDirectory,
                executable = "kscope-no-such-git-executable",
            )

            assertFalse(broken.rootIsWorkTree())
        }

    @Test
    fun `a root inside a work tree is reported as one`() = TwoRepositoryWorkspace().use { workspace ->
        TestGit.output(workspace.root, "init", "-q")

        assertTrue(WorkspaceRepositories(workspace.root, workspace.indexDirectory).rootIsWorkTree())
    }
}
