package io.github.krosstack.kscope.benchmark.agent.report

import kotlinx.serialization.Serializable

@Serializable
internal data class AggregateReport(
    val schemaVersion: Int = 1,
    val agent: String,
    val model: String?,
    val dryRun: Boolean,
    val budget: Int,
    val estimator: String,
    val promptVersion: String,
    val tasks: List<TaskStats>,
    val arms: List<ArmStats>,
    val failedRuns: List<RunIssue>,
    val missingRuns: List<RunIssue>,
    val warningRuns: List<RunIssue>,
)
