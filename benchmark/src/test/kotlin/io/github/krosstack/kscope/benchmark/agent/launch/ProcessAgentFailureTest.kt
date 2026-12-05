package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.benchmark.agent.FailureCode
import io.github.krosstack.kscope.benchmark.agent.telemetry.CodexEventParser
import io.github.krosstack.kscope.benchmark.agent.telemetry.ParseContext
import io.github.krosstack.kscope.benchmark.agent.workspace.GitCli
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProcessAgentFailureTest {
    private val directory = Files.createTempDirectory("kscope-agent-failure-test")
    private val javaName = if (isWindows()) "java.exe" else "java"
    private val java = Path.of(System.getProperty("java.home"), "bin", javaName)
    private val stub = directory.resolve("Agent.java").also {
        Files.writeString(
            it,
            "class Agent { public static void main(String[] args) { " +
                "System.out.println(\"{\\\"type\\\":\\\"turn.completed\\\"}\"); } }",
        )
    }
    private val request = AgentRequest(
        Workspace(directory, GitCli()),
        "",
        directory.resolve("prompt"),
        directory,
        directory.resolve("patch"),
    )
    private val adapter = object : AgentAdapter {
        override val name = "probe"
        override val model: String? = null
        override val executableName = "java"
        override val parser = CodexEventParser()

        override fun invocation(executable: Path, request: AgentRequest) =
            AgentInvocation(listOf(executable.toString(), stub.toString()), null)

        override fun environment(base: Map<String, String>): Map<String, String> = base
    }

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    @Test
    fun `wait failure retains telemetry and is reported as an agent lifecycle error`() {
        val runner = ProcessRunner(observeExit = { process, millis ->
            assertTrue(process.waitFor(millis, TimeUnit.MILLISECONDS))
            throw IOException("wait failed")
        })

        val result = execute(runner)

        assertEquals(FailureCode.AGENT_ERROR, result.failure?.code)
        assertEquals(1, result.telemetry.turns)
        assertTrue(result.failure?.detail.orEmpty().contains("WAIT"))
    }

    @Test
    fun `cleanup failure retains telemetry and does not report a missing executable`() {
        val result = executeWithCleanupFailure()

        assertEquals(FailureCode.AGENT_ERROR, result.failure?.code)
        assertEquals(1, result.telemetry.turns)
        assertTrue(result.failure?.detail.orEmpty().contains("CLEANUP_FILES"))
    }

    @Test
    fun `a supervisor start failure is reported separately from a missing agent executable`() {
        Files.createDirectory(directory.resolve("agent.err"))

        val result = execute(ProcessRunner())

        assertEquals(FailureCode.AGENT_ERROR, result.failure?.code)
        assertTrue(result.failure?.detail.orEmpty().contains("START_SUPERVISOR"))
    }

    @Test
    fun `timeout retains lifecycle diagnostics alongside its primary failure`() {
        val result = executeWithCleanupFailure(timedOut = true)

        assertEquals(FailureCode.TIMEOUT, result.failure?.code)
        assertTrue(result.failure?.detail.orEmpty().contains("stopped after"))
        assertTrue(result.failure?.detail.orEmpty().contains("CLEANUP_FILES"))
    }

    @Test
    fun `parsed failure retains lifecycle diagnostics alongside its primary failure`() {
        Files.writeString(
            stub,
            "class Agent { public static void main(String[] args) { " +
                "System.out.println(\"{\\\"type\\\":\\\"turn.failed\\\"," +
                "\\\"error\\\":{\\\"message\\\":\\\"401 unauthorized\\\"}}\"); } }",
        )

        val result = executeWithCleanupFailure()

        assertEquals(FailureCode.AUTHENTICATION, result.failure?.code)
        assertTrue(result.failure?.detail.orEmpty().contains("401 unauthorized"))
        assertTrue(result.failure?.detail.orEmpty().contains("CLEANUP_FILES"))
    }

    @Test
    fun `nonzero exit retains lifecycle diagnostics alongside its primary failure`() {
        Files.writeString(stub, "class Agent { public static void main(String[] args) { System.exit(7); } }")

        val result = executeWithCleanupFailure()

        assertEquals(FailureCode.NONZERO_EXIT, result.failure?.code)
        assertTrue(result.failure?.detail.orEmpty().contains("exit 7"))
        assertTrue(result.failure?.detail.orEmpty().contains("CLEANUP_FILES"))
    }

    @Test
    fun `command start failure retains lifecycle diagnostics alongside its primary failure`() {
        val result = executeWithCleanupFailure(executable = directory.resolve("absent"))

        assertEquals(FailureCode.EXECUTABLE_NOT_FOUND, result.failure?.code)
        assertTrue(result.failure?.detail.orEmpty().contains("absent"))
        assertTrue(result.failure?.detail.orEmpty().contains("CLEANUP_FILES"))
    }

    private fun executeWithCleanupFailure(timedOut: Boolean = false, executable: Path = java): AgentRun {
        var files: Path? = null
        val runner = ProcessRunner(observeExit = { process, millis ->
            assertTrue(process.waitFor(millis, TimeUnit.MILLISECONDS))
            files = Files.list(Path.of(System.getProperty("java.io.tmpdir"))).use { paths ->
                paths.filter { Files.isRegularFile(it.resolve("request")) }
                    .filter { Files.readString(it.resolve("request")).contains(directory.fileName.toString()) }
                    .findFirst().orElseThrow()
            }
            Files.createDirectories(checkNotNull(files).resolve("blocked/child"))
            !timedOut
        })
        return try {
            execute(runner, executable)
        } finally {
            files?.let(TemporaryTree::deleteEventually)
        }
    }

    private fun execute(runner: ProcessRunner, executable: Path = java): AgentRun =
        ProcessAgentExecutor(adapter, runner, executable = executable)
            .execute(request, ParseContext(emptySet(), emptySet(), directory.toString()), Duration.ofSeconds(30))
}
