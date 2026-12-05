package io.github.krosstack.kscope.benchmark.agent.telemetry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TelemetryAccumulatorTest {
    private val context = ParseContext(
        goldFiles = setOf("core/A.kt"),
        knownFiles = setOf("core/A.kt"),
        workspaceRoot = "/scratch/run/workspace",
    )
    private val line = TimedLine(1, 10L, "event")

    @Test
    fun `an absolute path outside the workspace is not a read of a workspace file`() {
        val accumulator = TelemetryAccumulator(context)

        accumulator.fileRead("/other-checkout/core/A.kt", line)

        val telemetry = accumulator.build(AgentTelemetry())
        assertEquals(listOf("<outside-workspace>"), telemetry.filesRead)
        assertNull(telemetry.firstGoldRead)
    }

    @Test
    fun `an equivalent Windows drive spelling is still a workspace file`() {
        val windows = ParseContext(context.goldFiles, context.knownFiles, "C:/scratch/run/workspace")
        val accumulator = TelemetryAccumulator(windows)

        accumulator.fileRead("/c/scratch/run/workspace/core/A.kt", line)

        val telemetry = accumulator.build(AgentTelemetry())
        assertEquals(listOf("core/A.kt"), telemetry.filesRead)
        assertEquals(Milestone(1, 10L), telemetry.firstGoldRead)
    }

    @Test
    fun `UNC root case does not lose read and edit milestones`() {
        val windows = ParseContext(context.goldFiles, context.knownFiles, "//server/share/workspace")
        val accumulator = TelemetryAccumulator(windows)

        accumulator.fileRead("//SERVER/SHARE/workspace/core/A.kt", line)
        accumulator.fileEdited("\\\\SERVER\\SHARE\\workspace\\core\\A.kt", TimedLine(2, 20L, "edit"))

        val telemetry = accumulator.build(AgentTelemetry())
        assertEquals(listOf("core/A.kt"), telemetry.filesRead)
        assertEquals(listOf("core/A.kt"), telemetry.filesEdited)
        assertEquals(Milestone(1, 10L), telemetry.firstGoldRead)
        assertEquals(Milestone(2, 20L), telemetry.firstGoldEdit)
    }

    @Test
    fun `known UNC aliases compare the whole root without regard to case`() {
        val paths = KnownPaths(context.knownFiles, "//server/share/workspace")

        assertEquals("core/A.kt", paths.aliasOf("//SERVER/SHARE/workspace/core/A.kt"))
        assertNull(paths.aliasOf("//OTHER/SHARE/workspace/core/A.kt"))
        assertNull(paths.aliasOf("//SERVER/OTHER/workspace/core/A.kt"))
        assertNull(paths.aliasOf("//SERVER/SHARE/workspace-other/core/A.kt"))
    }

    @Test
    fun `a matching root suffix gives no gold read or edit credit`() {
        val accumulator = TelemetryAccumulator(context)

        accumulator.fileRead("/workspace/core/A.kt", line)
        accumulator.fileEdited("/workspace/core/A.kt", line)

        val telemetry = accumulator.build(AgentTelemetry())
        assertEquals(listOf("<outside-workspace>"), telemetry.filesRead)
        assertEquals(listOf("<outside-workspace>"), telemetry.filesEdited)
        assertNull(telemetry.firstGoldRead)
        assertNull(telemetry.firstGoldEdit)
    }

    @Test
    fun `an extra prefix does not verify a workspace alias`() {
        val accumulator = TelemetryAccumulator(context)

        accumulator.fileRead("/unrelated/scratch/run/workspace/core/A.kt", line)

        assertEquals(listOf("<outside-workspace>"), accumulator.build(AgentTelemetry()).filesRead)
    }

    @Test
    fun `Unix root spellings remain case sensitive`() {
        val accumulator = TelemetryAccumulator(context)

        accumulator.fileRead("/SCRATCH/run/workspace/core/A.kt", line)

        assertEquals(listOf("<outside-workspace>"), accumulator.build(AgentTelemetry()).filesRead)
    }
}
