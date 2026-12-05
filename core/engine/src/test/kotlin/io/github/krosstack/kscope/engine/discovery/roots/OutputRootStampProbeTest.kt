package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.structure.TestGit
import io.github.krosstack.kscope.engine.workspaceStamp
import io.github.krosstack.kscope.engine.workspaceState
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class OutputRootStampProbeTest {
    @Test
    fun `editing only ignored output changes both workspace stamps`() {
        assumeTrue(TestGit.available())
        TestWorkspace("gradle-multi").use { workspace ->
            workspace.declareOutputs()
            workspace.commitWithIgnoredOutput()
            workspace.writeOutputs()
            workspace.write("$OUTPUT_DIRECTORY/app.js.map", "{}")
            workspace.engine(outputRegistry()).use { engine ->
                engine.update()
                val state = engine.workspaceState()
                val initial = state.stamp()
                val initialUncached = engine.workspaceStamp()
                assertEquals(initial, state.stamp())

                workspace.write(OUTPUT_FILE, "class ChangedOutput\n")
                val edited = state.stamp()
                assertNotEquals(initial, edited)
                val editedUncached = engine.workspaceStamp()
                assertNotEquals(initialUncached, editedUncached)

                workspace.write("$OUTPUT_DIRECTORY/app.js.map", "{\"version\":3}")
                val mapped = state.stamp()
                assertNotEquals(edited, mapped)
                assertNotEquals(editedUncached, engine.workspaceStamp())

                Files.delete(workspace.root.resolve(OUTPUT_NOTES))
                assertNotEquals(mapped, state.stamp())
            }
        }
    }
}
