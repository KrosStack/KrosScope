package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.engine.scope.ScanScope
import io.github.krosstack.kscope.engine.workspaceState
import io.github.krosstack.kscope.spi.CapabilityRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class OutputRootPollingTest {
    @Test
    fun `idle polls reuse discovery inputs and output declarations`() {
        TestWorkspace().use { workspace ->
            workspace.declareOutputs()
            workspace.write("Source.kt", "class Source")
            val detector = RecordingOutputDetector()
            workspace.engine(CapabilityRegistry(detectors = listOf(detector))).use { engine ->
                val state = engine.workspaceState()
                val initial = state.stamp()
                assertEquals(initial, state.stamp())
                assertEquals(listOf("Source.kt", OUTPUTS_FILE), detector.classified)
                assertEquals(1, detector.declarationsRead)
            }
        }
    }

    @Test
    fun `a changed input does not reread unchanged discovery inputs`() {
        TestWorkspace().use { workspace ->
            workspace.declareOutputs()
            workspace.write("Source.kt", "class Source")
            val detector = RecordingOutputDetector()
            workspace.engine(CapabilityRegistry(detectors = listOf(detector))).use { engine ->
                val state = engine.workspaceState()
                val initial = state.stamp()
                detector.classified.clear()
                workspace.write("Source.kt", "class ChangedSource")
                assertNotEquals(initial, state.stamp())
                assertEquals(listOf("Source.kt"), detector.classified)
                assertEquals(2, detector.declarationsRead)
            }
        }
    }

    @Test
    fun `unchanged declarations still observe output creation edits and removal`() {
        TestWorkspace().use { workspace ->
            workspace.declareOutputs("app/build/bundle bundler\n")
            val detector = RecordingOutputDetector()
            workspace.engine(CapabilityRegistry(detectors = listOf(detector))).use { engine ->
                val state = engine.workspaceState()
                val missing = state.stamp()
                workspace.write("app/build/bundle/out.js", "first")
                val created = state.stamp()
                assertNotEquals(missing, created)
                workspace.write("app/build/bundle/out.js", "changed")
                val edited = state.stamp()
                assertNotEquals(created, edited)
                workspace.delete("app/build/bundle/out.js")
                assertEquals(missing, state.stamp())
                assertEquals(listOf(OUTPUTS_FILE), detector.classified)
                assertEquals(1, detector.declarationsRead)
            }
        }
    }

    @Test
    fun `removed declarations and scope changes invalidate output roots`() {
        TestWorkspace().use { workspace ->
            workspace.declareOutputs("app/build/bundle bundler\n")
            workspace.write("app/build/bundle/out.js", "first")
            val detector = RecordingOutputDetector()
            var scope = ScanScope.ALL
            val registry = CapabilityRegistry(detectors = listOf(detector))
            workspace.engine(registry, scope = { scope }).use { engine ->
                val state = engine.workspaceState()
                state.stamp()
                workspace.delete(OUTPUTS_FILE)
                val removed = state.stamp()
                workspace.write("app/build/bundle/out.js", "changed")
                assertEquals(removed, state.stamp())
                workspace.declareOutputs("app/build/bundle bundler\n")
                val restored = state.stamp()
                scope = ScanScope(exclude = listOf("app/build/**"))
                val excluded = state.stamp()
                assertNotEquals(restored, excluded)
                workspace.write("app/build/bundle/out.js", "changed again")
                assertEquals(excluded, state.stamp())
                assertEquals(4, detector.declarationsRead)
                assertEquals(listOf(OUTPUTS_FILE, OUTPUTS_FILE, OUTPUTS_FILE), detector.classified)
            }
        }
    }

    @Test
    fun `replacing detectors invalidates cached output discovery`() {
        TestWorkspace().use { workspace ->
            workspace.declareOutputs()
            val original = RecordingOutputDetector()
            val replacement = RecordingOutputDetector()
            var registry = CapabilityRegistry(detectors = listOf(original))
            val config = WorkspaceConfig(workspace.root, workspace.indexDirectory)
            ScanEngine({ registry }, config).use { engine ->
                val state = engine.workspaceState()
                state.stamp()
                registry = CapabilityRegistry(detectors = listOf(replacement))
                state.stamp()
                assertEquals(1, original.declarationsRead)
                assertEquals(1, replacement.declarationsRead)
                assertEquals(listOf(OUTPUTS_FILE), replacement.classified)
            }
        }
    }
}
