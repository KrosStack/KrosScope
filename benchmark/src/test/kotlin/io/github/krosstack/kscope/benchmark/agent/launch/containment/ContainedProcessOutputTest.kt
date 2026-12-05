package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ContainedProcessOutputTest {
    private val directory = Files.createTempDirectory("kscope-contained-output-test")
    private val files = SupervisorFiles(Files.createDirectory(directory.resolve("supervisor")))
    private val spec = ProcessSpec(listOf(directory.resolve("unused").toString()), directory, emptyMap(), null, null)

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `terminating an exited supervisor preserves unread stdout and stderr`() {
        assertOutputSurvivesTermination(OutputClosingProcess())
    }

    @Test
    fun `terminating a live supervisor preserves unread stdout and stderr`() {
        assertOutputSurvivesTermination(OutputClosingProcess(alive = true))
    }

    private fun assertOutputSurvivesTermination(process: Process) {
        ContainedProcess.start(spec, { files }, { process }).use { contained ->
            contained.terminate()

            assertFalse(process.isAlive)
            assertEquals("output", process.inputStream.readAllBytes().toString(Charsets.UTF_8))
            assertEquals("errors", process.errorStream.readAllBytes().toString(Charsets.UTF_8))
        }
        assertFalse(Files.exists(files.directory))
    }
}
