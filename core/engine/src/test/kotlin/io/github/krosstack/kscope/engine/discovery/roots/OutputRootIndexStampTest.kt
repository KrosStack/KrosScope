package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.engine.structure.TestGit
import io.github.krosstack.kscope.engine.workspaceStamp
import io.github.krosstack.kscope.engine.workspaceState
import io.github.krosstack.kscope.spi.CapabilityRegistry
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class OutputRootIndexStampTest {
    @Test
    fun `index writes below a git ignored output root leave both stamps unchanged`() {
        assumeTrue(TestGit.available())
        TestWorkspace().use { workspace ->
            workspace.declareOutputs()
            workspace.commitWithIgnoredOutput()
            assertIndexExcluded(workspace, OUTPUT_DIRECTORY)
        }
    }

    @Test
    fun `index writes below a walked output root leave both stamps unchanged`() {
        TestWorkspace().use { workspace ->
            val output = "app/build/bundle"
            workspace.declareOutputs("$output bundler\n")
            assertIndexExcluded(workspace, output)
        }
    }

    private fun assertIndexExcluded(workspace: TestWorkspace, output: String) {
        val index = workspace.root.resolve("$output/cache")
        val config = WorkspaceConfig(workspace.root, index)
        val registry = CapabilityRegistry(detectors = listOf(OutputsFileDetector()))
        workspace.write("$output/app.js", "first")
        ScanEngine(registry, config).use { engine ->
            val state = engine.workspaceState()
            val initial = state.stamp()
            val initialUncached = engine.workspaceStamp()
            assertEquals(initial, state.stamp())
            assertEquals(initialUncached, engine.workspaceStamp())

            engine.createIndexDirectory()
            assertEquals(initial, state.stamp())
            assertEquals(initialUncached, engine.workspaceStamp())

            workspace.seedRepositoryId("11111111-1111-4111-8111-111111111111\n", index)
            assertEquals(initial, state.stamp())
            assertEquals(initialUncached, engine.workspaceStamp())
            workspace.seedRepositoryId("22222222-2222-4222-8222-222222222222\n", index)
            Files.writeString(index.resolve("semantic-scan.lock"), "")
            assertEquals(initial, state.stamp())
            assertEquals(initialUncached, engine.workspaceStamp())

            workspace.write("$output/app.js", "changed bundle")
            assertNotEquals(initial, state.stamp())
            assertNotEquals(initialUncached, engine.workspaceStamp())
        }
    }
}
