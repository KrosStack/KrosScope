package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.TemporaryRepositoryTest
import io.github.krosstack.kscope.benchmark.agent.launch.ChildEnvironment
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import java.nio.file.Files
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class TempWorkspacesProbeTest : TemporaryRepositoryTest("kscope-invalid-source-test") {
    @Test
    fun `a source outside Git leaves no allocated workspace directory`() {
        val owned = Files.createDirectory(base.resolve("probe"))
        val other = base.resolve("kscope-agent-bench-active")
        val edits = other.resolve("edits.txt")
        val command = PreparationCommand.of(owned.resolve("request")).dropLast(2) +
            listOf(TempWorkspacesProbe::class.java.name, owned.toString(), other.toString())
        val spec = ProcessSpec(
            command,
            owned,
            ChildEnvironment.isolatedGit(),
            null,
            base.resolve("probe.err"),
        )

        val outcome = ProcessRunner().run(spec, base.resolve("probe.out"), Duration.ofSeconds(30))

        assertEquals(false, outcome.timedOut)
        assertEquals(null, outcome.startFailure)
        assertEquals(0, outcome.exitCode, Files.readString(base.resolve("probe.err")))
        assertEquals("agent edits\n", Files.readString(edits))
    }
}
