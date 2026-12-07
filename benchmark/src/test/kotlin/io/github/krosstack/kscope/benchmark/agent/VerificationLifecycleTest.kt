package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import io.github.krosstack.kscope.benchmark.agent.report.AgentReportBuilder
import io.github.krosstack.kscope.benchmark.agent.report.ReportInput
import io.github.krosstack.kscope.benchmark.agent.verification.GradleLog
import io.github.krosstack.kscope.benchmark.agent.verification.TestOutcome
import io.github.krosstack.kscope.benchmark.agent.verification.VerificationAssessment
import io.github.krosstack.kscope.benchmark.agent.verification.Verifier
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import java.nio.file.Path
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class VerificationLifecycleTest : AgentRunnerFixture() {
    private val detail = "CLEANUP_FILES: supervisor files could not be deleted"

    @Test
    fun `verification lifecycle failure is stored as a failed run and retried by default`() {
        val task = prepare()
        val store = RunStore(out)
        val runner = runnerWith(store, failingVerifier())

        val first = runner.run(listOf(task), false)
        val record = assertNotNull(store.load("T01-A-r1"))
        val retried = runner.run(listOf(task), false)

        assertEquals(listOf("T01-A-r1"), first.failed)
        assertEquals(RunStatus.FAILED, record.status)
        assertEquals(RunFailure(FailureCode.WORKSPACE_ERROR, detail), record.failure)
        assertEquals(record.failure, record.verification?.failure)
        assertEquals(1, record.verification?.failToPassPassed)
        assertEquals(0, record.verification?.gradleExitCode)
        assertEquals(emptyList(), retried.reused)
        assertEquals(listOf("T01-A-r1"), retried.failed)
    }

    @Test
    fun `verification infrastructure failures are excluded from the task pass rate`() {
        val task = prepare()
        val store = RunStore(out)
        runnerWith(store, failingVerifier()).run(listOf(task), false)
        val binding = RunBinding(
            agent = "noop",
            model = null,
            budget = 2000,
            estimator = "o200k_base",
            promptVersion = "p8-1",
            dryRun = true,
        )

        val report = AgentReportBuilder.build(
            ReportInput(listOf(task.spec), listOf(Arm.A), 1, store.records(), binding),
        )

        val cell = report.tasks.single().cells.single()
        assertEquals(0, cell.completed)
        assertEquals(1, cell.failed)
        assertNull(cell.passRate)
        assertEquals("workspace error", report.failedRuns.single().reason)
    }

    @Test
    fun `keep failed explicitly reuses a verification infrastructure failure`() {
        val task = prepare()
        val store = RunStore(out)
        val attempt = single(NoopExecutor(), store, failingVerifier())
        val runner = AgentRunner(settings(keepFailed = true), store, attempt) {}

        runner.run(listOf(task), false)
        val resumed = runner.run(listOf(task), false)

        assertEquals(listOf("T01-A-r1"), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.failed)
        assertFalse(resumed.clean)
    }

    @Test
    fun `global timeout preserves verification cleanup failure details`() {
        val task = prepare()
        val store = RunStore(out)

        runnerWith(store, failingVerifier(timedOut = true), Duration.ofMinutes(2)).run(listOf(task), false)

        val record = assertNotNull(store.load("T01-A-r1"))
        assertEquals(RunStatus.FAILED, record.status)
        assertEquals(FailureCode.TIMEOUT, record.failure?.code)
        assertEquals(
            "the global time limit ended the verification; $detail",
            record.failure?.detail,
        )
        assertEquals(detail, record.verification?.failure?.detail)
    }

    @Test
    fun `a stored completed status cannot turn a verification failure into a reused verdict`() {
        val task = prepare()
        val store = RunStore(out)
        val runner = runnerWith(store, failingVerifier())
        runner.run(listOf(task), false)
        val record = assertNotNull(store.load("T01-A-r1"))
        store.save(record.copy(status = RunStatus.COMPLETED, failure = null))

        val resumed = runner.run(listOf(task), false)

        assertEquals(emptyList(), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.failed)
    }

    @Test
    fun `keeping a stored verification failure never satisfies the noop baseline expectation`() {
        val task = prepare()
        val store = RunStore(out)
        runnerWith(store, failingVerifier()).run(listOf(task), false)
        val record = assertNotNull(store.load("T01-A-r1"))
        store.save(record.copy(status = RunStatus.COMPLETED, failure = null))
        val runner = AgentRunner(settings(keepFailed = true), store, single(NoopExecutor(), store)) {}

        val resumed = runner.run(listOf(task), true)

        assertEquals(listOf("T01-A-r1"), resumed.reused)
        assertEquals(listOf("T01-A-r1"), resumed.failed)
        assertFalse(resumed.clean)
        assertEquals(1, resumed.mismatches.size)
    }

    private fun failingVerifier(timedOut: Boolean = false) = object : Verifier {
        override fun verify(
            task: AgentTask,
            workspace: Workspace,
            logDirectory: Path,
            limit: Duration?,
        ): VerificationRecord = VerificationAssessment.assess(
            task.spec,
            mapOf("p.GreetingTest#says" to TestOutcome.PASSED),
            GradleLog("", 0, timedOut, 1, failureDetail = detail),
        )
    }
}
