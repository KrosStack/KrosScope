package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import java.io.Closeable
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnixProcessGroupTest {
    private val directory = Files.createTempDirectory("kscope-unix-group-test")
    private val files = SupervisorFiles(directory)
    private var terminated = false

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `subreaper failure is persisted before terminating the supervisor group`() {
        files.writeRequest(
            ProcessSpec(
                listOf(directory.resolve("unused").toString()),
                directory,
                emptyMap(),
                null,
                directory.resolve("stderr"),
            ),
        )
        val group = failingGroup {
            assertEquals(0, files.outcome().exitCode)
            assertCleanupFailure()
        }

        ProcessSupervisor.run(files, { group }, { ProcessSupervisor.START }, { LifecycleProcess(exit = 0) })

        assertTrue(terminated)
        assertCleanupFailure()
    }

    @Test
    fun `shutdown cleanup persists a subreaper failure before terminating the group`() {
        files.writeResult("exit", "0")

        failingGroup { assertCleanupFailure() }.close()

        assertTrue(terminated)
        assertEquals(0, files.outcome().exitCode)
        assertCleanupFailure()
    }

    @Test
    fun `release failure survives subreaper failure before group termination`() {
        val group = failingGroup {
            assertEquals(
                listOf(ProcessPhase.RELEASE_COMMAND, ProcessPhase.CLEANUP_PROCESSES),
                files.outcome().failures.map { it.phase },
            )
        }

        ProcessSupervisor.run(files, { group }, { -1 })

        assertTrue(terminated)
    }

    private fun failingGroup(beforeTermination: () -> Unit) = UnixProcessGroup(
        Closeable { throw IOException("detached child cleanup timed out") },
        { files.writeFailure(ProcessPhase.CLEANUP_PROCESSES, it) },
        {
            beforeTermination()
            terminated = true
        },
    )

    private fun assertCleanupFailure() {
        val failure = files.outcome().failures.single()
        assertEquals(ProcessPhase.CLEANUP_PROCESSES, failure.phase)
        assertEquals("detached child cleanup timed out", failure.detail)
    }
}
