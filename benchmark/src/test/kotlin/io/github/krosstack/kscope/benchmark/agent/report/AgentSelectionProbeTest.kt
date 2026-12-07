package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.Arm
import io.github.krosstack.kscope.benchmark.agent.FailureCode
import io.github.krosstack.kscope.benchmark.agent.RunFailure
import io.github.krosstack.kscope.benchmark.agent.RunStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentSelectionProbeTest {
    @Test
    fun `failed and warned runs obey task arm and repetition selection`() {
        val records = listOf(
            ReportProbeData.record("T01", Arm.A, 1),
            ReportProbeData.record("T02", Arm.A, 1),
            ReportProbeData.record("T01", Arm.B, 1),
            ReportProbeData.record("T01", Arm.A, 2),
        ).map { record ->
            record.copy(
                status = RunStatus.FAILED,
                failure = RunFailure(FailureCode.TIMEOUT),
                telemetry = record.telemetry.copy(warnings = listOf("unexpected tools: Bash")),
            )
        }

        val report = AgentReportBuilder.build(
            ReportInput(listOf(ReportProbeData.spec("T01")), listOf(Arm.A), 1, records, ReportProbeData.binding),
        )

        assertEquals(listOf(RunIssue("T01", Arm.A, 1, "run timeout")), report.failedRuns)
        assertEquals(listOf(RunIssue("T01", Arm.A, 1, "unexpected tools: Bash")), report.warningRuns)
        assertEquals(emptyList(), report.missingRuns)
        assertEquals(1, report.tasks.single().cells.single().failed)
    }
}
