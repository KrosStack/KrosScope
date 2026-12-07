package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SupervisorStartupTest {
    private val directory = Files.createTempDirectory("kscope-supervisor-startup-test")
    private val files = SupervisorFiles(Files.createDirectory(directory.resolve("files")))
    private val spec = ProcessSpec(
        listOf(directory.resolve("unused").toString()),
        directory,
        emptyMap(),
        null,
        directory.resolve("stderr"),
    )

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `request write failure deletes the partially prepared directory`() {
        Files.createDirectory(files.directory.resolve("request"))

        val failure = assertFailsWith<ProcessStartException> { ContainedProcess.start(spec, { files }) }

        assertEquals(ProcessPhase.PREPARE_FILES, failure.failures.first().phase)
        assertFalse(Files.exists(files.directory))
    }

    @Test
    fun `supervisor start failure deletes all prepared request files`() {
        val invalid = ProcessSpec(spec.command, directory.resolve("absent"), emptyMap(), null, spec.stderr)

        val failure = assertFailsWith<ProcessStartException> { ContainedProcess.start(invalid, { files }) }

        assertEquals(ProcessPhase.START_SUPERVISOR, failure.failures.first().phase)
        assertFalse(Files.exists(files.directory))
    }

    @Test
    fun `directory creation failure retains the prepare phase`() {
        val failure = assertFailsWith<ProcessStartException> {
            ContainedProcess.start(spec, { throw IOException("creation failed") })
        }

        assertEquals(ProcessPhase.PREPARE_FILES, failure.failures.single().phase)
    }

    @Test
    fun `unexpected startup exception also releases prepared files`() {
        assertFailsWith<IllegalArgumentException> {
            ContainedProcess.start(spec, { files }, { throw IllegalArgumentException("invalid startup") })
        }

        assertFalse(Files.exists(files.directory))
    }

    @Test
    fun `failed preparation retains its phase when file cleanup also fails`() {
        Files.createDirectories(files.directory.resolve("request/blocked"))

        val failure = assertFailsWith<ProcessStartException> { ContainedProcess.start(spec, { files }) }

        assertEquals(listOf(ProcessPhase.PREPARE_FILES, ProcessPhase.CLEANUP_FILES), failure.failures.map { it.phase })
    }

    @Test
    fun `unexpected startup error retains cleanup failures as suppressed diagnostics`() {
        val failure = assertFailsWith<IllegalStateException> {
            ContainedProcess.start(spec, { files }, {
                Files.createDirectories(files.directory.resolve("blocked/child"))
                error("primary failure")
            })
        }

        assertEquals("primary failure", failure.message)
        val cleanup = failure.suppressed.single() as ProcessStartException
        assertEquals(ProcessPhase.CLEANUP_FILES, cleanup.failures.single().phase)
        assertFalse(Files.exists(files.directory.resolve("request")))
    }
}
