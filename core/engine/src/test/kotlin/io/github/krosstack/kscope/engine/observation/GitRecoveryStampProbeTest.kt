package io.github.krosstack.kscope.engine.observation

import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.structure.TestGit
import io.github.krosstack.kscope.engine.workspaceStamp
import io.github.krosstack.kscope.engine.workspaceState
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class GitRecoveryStampProbeTest {
    @Test
    fun `an observer retries unavailable git and observes a later empty commit`() {
        TestWorkspace().use { workspace ->
            TestGit.output(workspace.root, "init", "-q")
            emptyCommit(workspace.root, "initial")
            workspace.write("Source.kt", "class Source\n")
            workspace.engine().use { engine ->
                val parked = workspace.root.resolveSibling("parked")
                Files.move(workspace.root, parked)
                val state = try {
                    engine.workspaceState().also { assertEquals(null, it.gitDirectory) }
                } finally {
                    Files.move(parked, workspace.root)
                }
                val before = state.stamp()
                val freshBefore = engine.workspaceStamp()
                emptyCommit(workspace.root, "next")

                assertNotEquals(freshBefore, engine.workspaceStamp())
                assertNotEquals(before, state.stamp())
            }
        }
    }

    private fun emptyCommit(root: Path, message: String) {
        TestGit.output(
            root,
            "-c",
            "user.name=Probe",
            "-c",
            "user.email=probe@example.test",
            "commit",
            "--allow-empty",
            "-qm",
            message,
        )
    }
}
