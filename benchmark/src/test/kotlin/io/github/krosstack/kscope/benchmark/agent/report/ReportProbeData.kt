package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.AgentTaskSpec
import io.github.krosstack.kscope.benchmark.agent.Arm
import io.github.krosstack.kscope.benchmark.agent.RunBinding
import io.github.krosstack.kscope.benchmark.agent.RunRecord
import io.github.krosstack.kscope.benchmark.agent.RunStatus
import io.github.krosstack.kscope.benchmark.agent.RunTiming
import io.github.krosstack.kscope.benchmark.agent.VerifySpec

internal object ReportProbeData {
    val binding = RunBinding(
        agent = "claude",
        model = "model",
        budget = 2000,
        estimator = "estimator",
        promptVersion = "prompt",
        dryRun = false,
    )

    fun spec(id: String): AgentTaskSpec = AgentTaskSpec(
        id = id,
        title = id,
        category = "bugfix",
        statement = "Fix the task",
        goldFiles = listOf("src/One.kt", "src/Two.kt"),
        verify = VerifySpec(listOf(":test")),
        failToPass = listOf("Example#works"),
        passToPass = emptyList(),
    )

    fun record(task: String, arm: Arm, repeat: Int): RunRecord = RunRecord(
        taskId = task,
        arm = arm,
        repeat = repeat,
        agent = binding.agent,
        model = binding.model,
        dryRun = false,
        status = RunStatus.COMPLETED,
        timing = RunTiming("2026-01-01T00:00:00Z"),
    )
}
