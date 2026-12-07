package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.AgentTaskSpec
import io.github.krosstack.kscope.benchmark.agent.Arm
import io.github.krosstack.kscope.benchmark.agent.RunBinding
import io.github.krosstack.kscope.benchmark.agent.RunRecord

internal class ReportInput(
    val tasks: List<AgentTaskSpec>,
    val arms: List<Arm>,
    val repeats: Int,
    records: List<RunRecord>,
    val binding: RunBinding,
) {
    private val taskIds = tasks.map { it.id }.toSet()
    val records = records.filter { it.taskId in taskIds && it.arm in arms && it.repeat in 1..repeats }
}
