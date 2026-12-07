package io.github.krosstack.kscope.benchmark.agent

internal class PlannedRun(val task: AgentTask, val arm: Arm, val repeat: Int) {
    val key: String get() = RunRecord.runKey(task.id, arm, repeat)
}
