package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import io.github.krosstack.kscope.benchmark.agent.report.AggregateReport
import io.github.krosstack.kscope.benchmark.runAgentCommand
import kotlinx.serialization.decodeFromString
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class AgentReportCommandTest : AgentRunnerFixture() {
    private val binding = RunBinding(
        agent = "noop",
        model = null,
        budget = 2000,
        estimator = "o200k_base",
        promptVersion = "p",
        dryRun = true,
        repeats = 3,
    )

    @Test
    fun `a report of an interrupted run lists the repetitions that never started`() {
        val task = prepare()
        val store = RunStore(out)
        assertNull(store.bind(binding))
        AgentRunner(settings(), store, single(NoopExecutor(), store)) {}.run(listOf(task), true)
        val reportDirectory = base.resolve("report")
        val arguments = listOf(
            "agent-report", "--input", out.toString(), "--out", reportDirectory.toString(),
            "--tasks", base.resolve("tasks").toString(), "--arms", "A",
        )

        assertEquals(0, runAgentCommand(arguments) {})

        val written = Files.readString(reportDirectory.resolve("aggregate.json"))
        val report = agentJson.decodeFromString<AggregateReport>(written)
        assertEquals(listOf(2, 3), report.missingRuns.map { it.repeat })
    }

    @Test
    fun `the scheduled repetitions grow with a later command and never shrink`() {
        val store = RunStore(out)

        assertNull(store.bind(binding.copy(repeats = 2)))
        assertNull(store.bind(binding.copy(repeats = 3)))
        assertNull(store.bind(binding.copy(repeats = 1)))

        assertEquals(3, store.binding()?.repeats)
    }

    @Test
    fun `exported aggregates preserve no verdict for stored verification infrastructure failures`() {
        val task = prepare()
        val store = RunStore(out)
        assertNull(store.bind(binding.copy(repeats = 1)))
        AgentRunner(settings(), store, single(NoopExecutor(), store)) {}.run(listOf(task), true)
        val original = assertNotNull(store.load("T01-A-r1"))
        val verification = assertNotNull(original.verification).copy(
            failure = RunFailure(FailureCode.WORKSPACE_ERROR, "CLEANUP_FILES: deletion failed"),
        )
        store.save(original.copy(verification = verification))
        val stored = agentJson.decodeFromString<RunRecord>(Files.readString(out.resolve("runs/T01-A-r1.json")))
        assertNull(stored.verification?.passed)
        val reportDirectory = base.resolve("report")
        val arguments = listOf(
            "agent-report", "--input", out.toString(), "--out", reportDirectory.toString(),
            "--tasks", base.resolve("tasks").toString(), "--arms", "A",
        )

        assertEquals(0, runAgentCommand(arguments) {})

        val report = agentJson.decodeFromString<AggregateReport>(
            Files.readString(reportDirectory.resolve("aggregate.json")),
        )
        val cell = report.tasks.single().cells.single()
        assertEquals(0, cell.completed)
        assertEquals(1, cell.failed)
        assertNull(cell.passRate)
        assertNull(report.arms.single().tokensPerSolvedTask)
        assertEquals("workspace error", report.failedRuns.single().reason)
    }
}
