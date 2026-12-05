package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessFailure
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.containment.ContainedProcess
import io.github.krosstack.kscope.benchmark.agent.launch.containment.OutputClosingProcess
import io.github.krosstack.kscope.benchmark.agent.launch.containment.SupervisorFiles
import java.io.IOException
import java.nio.file.Files
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProcessExecutionTest {
    private val directory = Files.createTempDirectory("kscope-execution-test")
    private val files = SupervisorFiles(Files.createDirectory(directory.resolve("supervisor")))
    private val spec = ProcessSpec(listOf(directory.resolve("unused").toString()), directory, emptyMap(), null, null)
    private val process = OutputClosingProcess(onTermination = {
        files.writeResult("exit", "7")
        files.writeFailure(ProcessPhase.CLEANUP_PROCESSES, IOException("detached child did not stop"))
    })
    private val diagnostic = ProcessFailure(ProcessPhase.CLEANUP_PROCESSES, "detached child did not stop")

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `timeout keeps a null exit code when shutdown publishes an exit and diagnostics`() {
        val contained = ContainedProcess.start(spec, { files }, { process })
        val execution = ProcessExecution(contained, System.nanoTime())

        val outcome = execution.run(directory.resolve("stdout"), Duration.ofSeconds(1)) { _, _ -> false }

        assertTrue(outcome.timedOut)
        assertNull(outcome.exitCode)
        assertEquals(listOf(diagnostic), outcome.failures)
        assertFalse(Files.exists(files.directory))
    }

    @Test
    fun `wait failure keeps a null exit code when shutdown publishes an exit and diagnostics`() {
        val contained = ContainedProcess.start(spec, { files }, { process })
        val execution = ProcessExecution(contained, System.nanoTime())

        val outcome = execution.run(directory.resolve("stdout"), Duration.ofSeconds(1)) { _, _ ->
            throw IOException("wait failed")
        }

        assertFalse(outcome.timedOut)
        assertNull(outcome.exitCode)
        assertEquals(listOf(ProcessFailure(ProcessPhase.WAIT, "wait failed"), diagnostic), outcome.failures)
        assertFalse(Files.exists(files.directory))
    }
}
