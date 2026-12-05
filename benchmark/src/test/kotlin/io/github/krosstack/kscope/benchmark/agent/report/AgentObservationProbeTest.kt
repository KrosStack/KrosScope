package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.Arm
import io.github.krosstack.kscope.benchmark.agent.ContextRecord
import io.github.krosstack.kscope.benchmark.agent.GoldRecord
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentObservationProbeTest {
    @Test
    fun `aggregate costs count observed prices instead of completed repetitions`() {
        val records = listOf("T01" to listOf(1.0, null), "T02" to listOf(3.0, 3.0)).flatMap { (task, costs) ->
            costs.mapIndexed { index, cost ->
                val base = ReportProbeData.record(task, Arm.A, index + 1)
                base.copy(telemetry = base.telemetry.copy(costUsd = cost))
            }
        }

        val report = AgentReportBuilder.build(
            ReportInput(
                listOf("T01", "T02").map(ReportProbeData::spec),
                listOf(Arm.A),
                2,
                records,
                ReportProbeData.binding,
            ),
        )

        assertEquals(listOf(1.0, 3.0), report.tasks.map { it.cells.single().meanCostUsd })
        assertEquals(7.0 / 3.0, report.arms.single().cell.meanCostUsd)
    }

    @Test
    fun `aggregate optional gold metrics and context precision count their own observations`() {
        val records = listOf(
            observed("T01", 1, listOf("src/One.kt"), listOf("extra.kt")),
            ReportProbeData.record("T01", Arm.B, 2),
            observed("T02", 1, listOf("src/One.kt", "src/Two.kt"), emptyList()),
            observed("T02", 2, listOf("src/One.kt", "src/Two.kt"), emptyList()),
        )

        val report = AgentReportBuilder.build(
            ReportInput(
                listOf("T01", "T02").map(ReportProbeData::spec),
                listOf(Arm.B),
                2,
                records,
                ReportProbeData.binding,
            ),
        )

        val total = report.arms.single().cell
        assertEquals(5.0 / 6.0, total.meanGoldRecall)
        assertEquals(1.0 / 3.0, total.meanUnnecessaryFiles)
        assertEquals(5.0 / 6.0, total.meanContextPrecision)
    }

    private fun observed(task: String, repeat: Int, hit: List<String>, extra: List<String>) =
        ReportProbeData.record(task, Arm.B, repeat).copy(
            gold = GoldRecord(
                modifiedFiles = (hit + extra).sorted(),
                goldFilesHit = hit,
                goldFilesMissed = listOf("src/One.kt", "src/Two.kt").filter { it !in hit },
                unnecessaryFiles = extra,
            ),
            context = ContextRecord(files = (hit + extra).sorted(), goldFilesInContext = hit.size),
        )
}
