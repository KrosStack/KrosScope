package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.TemporaryRepositoryTest
import io.github.krosstack.kscope.benchmark.agent.launch.ExecutableLocator
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExecutableResolutionTest : TemporaryRepositoryTest("kscope-executable-resolution") {
    @Test
    fun `supervisor receives the harness PATH executable despite workspace and child PATH shadows`() {
        val name = if (isWindows()) "git.exe" else "git"
        val shadow = base.resolve(name)
        Files.writeString(shadow, "workspace controlled")
        val files = SupervisorFiles(Files.createDirectory(base.resolve("supervisor")))
        val spec = ProcessSpec(listOf("git", "--version"), base, mapOf("PATH" to base.toString()), null, null)

        files.writeRequest(spec)

        val executable = Path.of(files.builder().command().first())
        assertTrue(executable.isAbsolute)
        assertFalse(executable == shadow)
        assertEquals(ExecutableLocator.find("git"), executable)
        assertEquals(listOf("--version"), files.builder().command().drop(1))
    }

    @Test
    fun `relative PATH entries never authorize working directory executables`() {
        val directory = Path.of("").toAbsolutePath().relativize(base)
        val name = if (isWindows()) "probe.exe" else "probe"
        Files.writeString(base.resolve(name), "workspace controlled")

        assertNull(ExecutableLocator.find(name, mapOf("PATH" to "$directory${File.pathSeparator}.")))
    }

    @Test
    fun `an unresolved bare name fails before starting a supervisor`() {
        val spec = ProcessSpec(listOf("kscope-no-such-harness-executable"), base, emptyMap(), null, null)
        var supervisors = 0

        val failure = kotlin.test.assertFailsWith<ProcessStartException> {
            ContainedProcess.start(spec, startSupervisor = {
                supervisors++
                throw java.io.IOException("must not launch")
            })
        }

        assertEquals(0, supervisors)
        assertTrue(failure.failures.single().detail.contains("kscope-no-such-harness-executable"))
    }

    @Test
    fun `a workspace executable needs an explicit workspace path`() {
        val spec = ProcessSpec(listOf("./wrapper"), base, System.getenv(), null, null)

        val outcome = ProcessRunner().run(spec, base.resolve("output"), Duration.ofSeconds(5))

        assertNull(outcome.exitCode)
        assertTrue(assertNotNull(outcome.startFailure).contains("explicit"))
    }
}
