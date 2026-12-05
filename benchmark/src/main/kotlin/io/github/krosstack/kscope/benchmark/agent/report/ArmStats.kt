package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.Arm
import kotlinx.serialization.Serializable

@Serializable
internal data class ArmStats(
    val arm: Arm,
    val cell: CellStats,
    val tokensPerSolvedTask: Double?,
    val costPerSolvedTask: Double?,
    val tokenRatioToA: Double?,
    val costRatioToA: Double?,
)
