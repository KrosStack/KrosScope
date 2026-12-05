package io.github.krosstack.kscope.benchmark.agent

internal object RunPlan {
    fun build(tasks: List<AgentTask>, arms: List<Arm>, repeats: Int, seed: Long): List<PlannedRun> =
        (1..repeats).flatMap { repeat ->
            tasks.flatMap { task ->
                val random = java.util.Random(seed * SEED_MIX + task.id.hashCode() * REPEAT_MIX + repeat)
                arms.shuffled(random).map { arm -> PlannedRun(task, arm, repeat) }
            }
        }

    private const val SEED_MIX = 1_000_003L
    private const val REPEAT_MIX = 31L
}
