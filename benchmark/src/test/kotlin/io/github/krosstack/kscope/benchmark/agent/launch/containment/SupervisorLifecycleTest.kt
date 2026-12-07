package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SupervisorLifecycleTest {
    private val directory = Files.createTempDirectory("kscope-supervisor-lifecycle-test")
    private val files = SupervisorFiles(directory)
    private var closed = false
    private val containment = object : ProcessContainment {
        override fun close() {
            closed = true
        }
    }

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `containment failure prevents command release and is classified separately`() {
        ProcessSupervisor.run(files, establish = { throw IOException("containment failed") })

        assertEquals(ProcessPhase.ESTABLISH_CONTAINMENT, files.outcome().failures.single().phase)
        assertFalse(Files.exists(files.ready))
    }

    @Test
    fun `release failure closes containment without becoming a command start failure`() {
        ProcessSupervisor.run(files, { containment }, { throw IOException("release failed") })

        assertEquals(ProcessPhase.RELEASE_COMMAND, files.outcome().failures.single().phase)
        assertTrue(closed)
    }

    @Test
    fun `command start failure is preserved when containment cleanup also fails`() {
        prepare()
        val failing = failingContainment()

        ProcessSupervisor.run(files, { failing }, { ProcessSupervisor.START }, { throw IOException("start failed") })

        assertEquals(
            listOf(ProcessPhase.START_COMMAND, ProcessPhase.CLEANUP_PROCESSES),
            files.outcome().failures.map { it.phase },
        )
    }

    @Test
    fun `completed command exit survives containment cleanup failure`() {
        prepare()
        val failing = failingContainment()

        ProcessSupervisor.run(files, { failing }, { ProcessSupervisor.START }, { LifecycleProcess(exit = 7) })

        val outcome = files.outcome()
        assertEquals(7, outcome.exitCode)
        assertEquals(ProcessPhase.CLEANUP_PROCESSES, outcome.failures.single().phase)
    }

    @Test
    fun `wait failure closes containment and retains its own phase`() {
        prepare()

        ProcessSupervisor.run(
            files,
            { containment },
            { ProcessSupervisor.START },
            { LifecycleProcess(waitFails = true) },
        )

        assertEquals(ProcessPhase.WAIT, files.outcome().failures.single().phase)
        assertTrue(closed)
    }

    @Test
    fun `file deletion attempts every entry even after one cannot be deleted`() {
        Files.createDirectories(directory.resolve("blocked/child"))
        Files.writeString(directory.resolve("request"), "sensitive")

        kotlin.test.assertFailsWith<IOException> { files.delete() }

        assertFalse(Files.exists(directory.resolve("request")))
    }

    @Test
    fun `missing release signal closes containment and reports the release phase`() {
        ProcessSupervisor.run(files, { containment }, { -1 })

        assertEquals(ProcessPhase.RELEASE_COMMAND, files.outcome().failures.single().phase)
        assertTrue(closed)
    }

    private fun prepare() {
        files.writeRequest(
            ProcessSpec(
                listOf(directory.resolve("unused").toString()),
                directory,
                emptyMap(),
                null,
                directory.resolve("stderr"),
            ),
        )
    }

    private fun failingContainment(): ProcessContainment = object : ProcessContainment {
        override fun close(): Unit = throw IOException("cleanup failed")
    }
}
