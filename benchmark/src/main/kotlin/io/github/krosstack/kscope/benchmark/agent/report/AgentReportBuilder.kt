package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.AgentTaskSpec
import io.github.krosstack.kscope.benchmark.agent.Arm
import io.github.krosstack.kscope.benchmark.agent.ContextRecord
import io.github.krosstack.kscope.benchmark.agent.RunRecord
import kotlin.math.exp
import kotlin.math.ln

internal object AgentReportBuilder {
    fun build(input: ReportInput): AggregateReport {
        val perTask = input.tasks.map { spec ->
            TaskStats(spec.id, spec.title, input.arms.map { arm -> cell(listOf(spec), arm, input) })
        }
        val failed = input.records.filter { !it.completed }.sortedBy { it.key }.map {
            RunIssue(it.taskId, it.arm, it.repeat, it.effectiveFailure?.code?.label ?: "unknown")
        }
        val warned = input.records.filter { it.telemetry.warnings.isNotEmpty() }.sortedBy { it.key }.map {
            RunIssue(it.taskId, it.arm, it.repeat, it.telemetry.warnings.joinToString("; "))
        }
        return AggregateReport(
            agent = input.binding.agent,
            model = input.binding.model,
            dryRun = input.binding.dryRun,
            budget = input.binding.budget,
            estimator = input.binding.estimator,
            promptVersion = input.binding.promptVersion,
            tasks = perTask,
            arms = armStats(input, perTask),
            failedRuns = failed,
            missingRuns = missing(input),
            warningRuns = warned,
        )
    }

    private fun missing(input: ReportInput): List<RunIssue> {
        val known = input.records.map { it.key }.toSet()
        return input.tasks.flatMap { spec ->
            input.arms.flatMap { arm ->
                (1..input.repeats).filter { RunRecord.runKey(spec.id, arm, it) !in known }
                    .map { RunIssue(spec.id, arm, it, "not run") }
            }
        }
    }

    private fun cell(specs: List<AgentTaskSpec>, arm: Arm, input: ReportInput): CellStats {
        val byId = specs.associateBy { it.id }
        val records = input.records.filter { it.taskId in byId && it.arm == arm }
        val done = records.filter { it.completed }
        fun goldCount(record: RunRecord) = byId.getValue(record.taskId).goldFiles.size.coerceAtLeast(1).toDouble()
        val telemetry = done.map { it.telemetry }
        val withContext = done.filter { it.context.files.isNotEmpty() }
        val retrievals = if (arm.usesContext) done else emptyList()
        val cache = telemetry.sumOf { it.cacheReadTokens }
        val prompt = telemetry.sumOf { it.cacheReadTokens + it.cacheCreationTokens + it.inputTokens }
        return CellStats(
            arm = arm,
            scheduled = input.repeats * specs.size,
            completed = done.size,
            failed = records.size - done.size,
            missing = (input.repeats * specs.size - records.size).coerceAtLeast(0),
            successes = done.count { it.verification?.verdict == true },
            passRate = ratio(done.count { it.verification?.verdict == true }.toDouble(), done.size.toDouble()),
            meanTotalTokens = mean(telemetry.map { it.totalTokens.toDouble() }),
            meanUncachedTokens = mean(telemetry.map { it.uncachedTokens.toDouble() }),
            meanCostUsd = mean(telemetry.mapNotNull { it.costUsd }),
            meanTurns = mean(telemetry.map { it.turns.toDouble() }),
            meanToolCalls = mean(telemetry.map { it.toolCallTotal.toDouble() }),
            meanWallSeconds = mean(telemetry.map { it.wallMs / MILLIS }),
            meanContextTokens = mean(done.map { it.context.tokens.toDouble() }),
            meanGoldRecall = mean(done.mapNotNull { run -> run.gold?.let { it.goldFilesHit.size / goldCount(run) } }),
            meanContextRecall = mean(retrievals.map { it.context.goldFilesInContext / goldCount(it) }),
            meanContextPrecision = mean(withContext.map { precision(it.context) }),
            meanUnnecessaryFiles = mean(done.mapNotNull { it.gold?.unnecessaryFiles?.size?.toDouble() }),
            meanFirstGoldReadEvent = mean(telemetry.mapNotNull { it.firstGoldRead?.eventIndex?.toDouble() }),
            meanFirstGoldEditEvent = mean(telemetry.mapNotNull { it.firstGoldEdit?.eventIndex?.toDouble() }),
            cacheHitRatio = ratio(cache.toDouble(), prompt.toDouble()),
            cacheReadTokens = cache,
            promptTokens = prompt,
        )
    }

    private fun armStats(input: ReportInput, tasks: List<TaskStats>): List<ArmStats> = input.arms.map { arm ->
        val total = cell(input.tasks, arm, input).copy(meanFirstGoldReadEvent = null, meanFirstGoldEditEvent = null)
        ArmStats(
            arm = arm,
            cell = total,
            tokensPerSolvedTask = solvedNormalized(input, arm) { it.telemetry.totalTokens.toDouble() },
            costPerSolvedTask = solvedNormalized(input, arm) { it.telemetry.costUsd },
            tokenRatioToA = pairedRatio(tasks, arm) { it.meanTotalTokens },
            costRatioToA = pairedRatio(tasks, arm) { it.meanCostUsd },
        )
    }

    private fun solvedNormalized(input: ReportInput, arm: Arm, value: (RunRecord) -> Double?): Double? {
        val measured = input.records.filter { it.arm == arm && it.completed && value(it) != null }
        val spent = measured.sumOf { value(it) ?: 0.0 }
        return ratio(spent, measured.count { it.verification?.verdict == true }.toDouble())
    }

    private fun pairedRatio(tasks: List<TaskStats>, arm: Arm, value: (CellStats) -> Double?): Double? {
        if (arm == Arm.A) return null
        val logs = tasks.mapNotNull { task ->
            val base = task.cells.firstOrNull { it.arm == Arm.A }?.let(value)
            val other = task.cells.firstOrNull { it.arm == arm }?.let(value)
            val ratio = if (base != null && other != null) other / base else null
            ratio?.takeIf { it > 0 && it.isFinite() }?.let(::ln)
        }
        return if (logs.isEmpty()) null else exp(logs.average())
    }

    private fun mean(values: List<Double>): Double? = if (values.isEmpty()) null else values.average()

    private fun ratio(numerator: Double, denominator: Double): Double? =
        if (denominator > 0) numerator / denominator else null

    private fun precision(context: ContextRecord): Double = context.goldFilesInContext.toDouble() / context.files.size

    private const val MILLIS = 1000.0
}
