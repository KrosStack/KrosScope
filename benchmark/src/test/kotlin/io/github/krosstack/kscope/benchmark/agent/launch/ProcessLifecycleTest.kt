package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.TemporaryTree
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProcessLifecycleTest {
    private val directory = Files.createTempDirectory("kscope-lifecycle-test")
    private val javaName = if (isWindows()) "java.exe" else "java"
    private val java = Path.of(System.getProperty("java.home"), "bin", javaName).toString()
    private val stub = directory.resolve("Probe.java").also {
        Files.writeString(
            it,
            "class Probe { public static void main(String[] args) { System.out.println(\"completed\"); } }",
        )
    }
    private val command = listOf(java, stub.toString())
    private val spec = ProcessSpec(command, directory, System.getenv(), null, directory.resolve("stderr"))

    @AfterTest
    fun cleanUp() {
        Thread.interrupted()
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `file cleanup failure preserves the command exit and collected output`() {
        var files: Path? = null
        val runner = ProcessRunner(observeExit = { process, millis ->
            val finished = process.waitFor(millis, TimeUnit.MILLISECONDS)
            val root = supervisorDirectory()
            files = root
            Files.createDirectories(root.resolve("blocked/child"))
            finished
        })

        val outcome = try {
            runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))
        } finally {
            files?.let(TemporaryTree::deleteEventually)
        }

        assertEquals(0, outcome.exitCode)
        assertNull(outcome.startFailure)
        assertEquals(listOf("completed"), outcome.lines.map { it.text })
        assertTrue(outcome.failures.any { it.phase == ProcessPhase.CLEANUP_FILES })
    }

    @Test
    fun `completed command is not timed out while its supervisor is cleaning up`() {
        Files.writeString(
            stub,
            "class Probe { public static void main(String[] args) throws Exception { " +
                "new java.util.concurrent.CountDownLatch(1).await(); } }",
        )
        val runner = ProcessRunner(beforeObservation = {
            Files.writeString(supervisorDirectory().resolve("result"), "exit=7")
        })

        val outcome = runner.run(spec, directory.resolve("stdout"), Duration.ofMillis(1))

        assertFalse(outcome.timedOut)
        assertEquals(7, outcome.exitCode)
    }

    @Test
    fun `timeout collects supervisor diagnostics written during shutdown`() {
        val runner = ProcessRunner(observeExit = { process, millis ->
            assertTrue(process.waitFor(millis, TimeUnit.MILLISECONDS))
            Files.writeString(
                supervisorDirectory().resolve("result"),
                "failures=1\nphase.0=CLEANUP_PROCESSES\nerror.0=detached child did not stop",
            )
            false
        })

        val outcome = runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))

        assertTrue(outcome.timedOut)
        assertEquals(
            listOf(ProcessFailure(ProcessPhase.CLEANUP_PROCESSES, "detached child did not stop")),
            outcome.failures,
        )
    }

    @Test
    fun `wait failure is not an executable start failure`() {
        val runner = ProcessRunner(observeExit = { _, _ -> throw IOException("wait failed") })

        val outcome = runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))

        assertNull(outcome.startFailure)
        assertEquals(ProcessPhase.WAIT, outcome.failures.first().phase)
    }

    @Test
    fun `output file failure is reported without losing the command exit`() {
        val outcome = ProcessRunner().run(spec, directory.resolve("missing/stdout"), Duration.ofSeconds(30))

        assertEquals(0, outcome.exitCode)
        assertNull(outcome.startFailure)
        assertEquals(listOf("completed"), outcome.lines.map { it.text })
        assertTrue(outcome.failures.any { it.phase == ProcessPhase.COLLECT_OUTPUT })
    }

    @Test
    fun `shutdown cleanup releases supervisor files before the runner resumes`() {
        val runner = ProcessRunner(observeExit = { _, _ ->
            val files = supervisorDirectory()
            LiveProcesses.closeAll()
            assertFalse(Files.exists(files))
            true
        })

        runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))
    }

    @Test
    fun `interruption releases supervisor resources and preserves interruption`() {
        var process: Process? = null
        var files: Path? = null
        val runner = ProcessRunner(observeExit = { supervisor, _ ->
            process = supervisor
            files = supervisorDirectory()
            Thread.currentThread().interrupt()
            throw InterruptedException("interrupted")
        })

        assertFailsWith<InterruptedException> {
            runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))
        }

        assertFalse(checkNotNull(process).isAlive)
        assertFalse(Files.exists(checkNotNull(files)))
        assertTrue(Thread.currentThread().isInterrupted)
    }

    @Test
    fun `timeout remains a timeout when file cleanup fails`() {
        var files: Path? = null
        val runner = ProcessRunner(observeExit = { _, _ ->
            files = supervisorDirectory()
            Files.createDirectories(checkNotNull(files).resolve("blocked/child"))
            false
        })

        val outcome = try {
            runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))
        } finally {
            files?.let(TemporaryTree::deleteEventually)
        }

        assertTrue(outcome.timedOut)
        assertNull(outcome.startFailure)
        assertTrue(outcome.failures.any { it.phase == ProcessPhase.CLEANUP_FILES })
    }

    @Test
    fun `invalid exit status preserves output and reports a result collection failure`() {
        val runner = ProcessRunner(observeExit = { process, millis ->
            val finished = process.waitFor(millis, TimeUnit.MILLISECONDS)
            Files.writeString(supervisorDirectory().resolve("result"), "exit=invalid")
            finished
        })

        val outcome = runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))

        assertNull(outcome.startFailure)
        assertEquals(listOf("completed"), outcome.lines.map { it.text })
        assertEquals(ProcessPhase.WAIT, outcome.failures.single().phase)
    }

    private fun supervisorDirectory(): Path = Files.list(Path.of(System.getProperty("java.io.tmpdir"))).use { paths ->
        paths.filter { Files.isRegularFile(it.resolve("request")) }
            .filter { Files.readString(it.resolve("request")).contains(directory.fileName.toString()) }
            .findFirst().orElseThrow()
    }
}
