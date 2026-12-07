package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.Arm
import kotlinx.serialization.Serializable

@Serializable
internal data class CellStats(
    val arm: Arm,
    val scheduled: Int,
    val completed: Int,
    val failed: Int,
    val missing: Int,
    val successes: Int,
    val passRate: Double?,
    val meanTotalTokens: Double?,
    val meanUncachedTokens: Double?,
    val meanCostUsd: Double?,
    val meanTurns: Double?,
    val meanToolCalls: Double?,
    val meanWallSeconds: Double?,
    val meanContextTokens: Double?,
    val meanGoldRecall: Double?,
    val meanContextRecall: Double?,
    val meanContextPrecision: Double?,
    val meanUnnecessaryFiles: Double?,
    val meanFirstGoldReadEvent: Double?,
    val meanFirstGoldEditEvent: Double?,
    val cacheHitRatio: Double?,
    val cacheReadTokens: Long = 0,
    val promptTokens: Long = 0,
)
