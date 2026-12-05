package io.github.krosstack.kscope.benchmark.realrepos.context

import io.github.krosstack.kscope.benchmark.context.ContextAggregates
import io.github.krosstack.kscope.benchmark.context.ContextBudgetResult
import io.github.krosstack.kscope.benchmark.context.ContextScores
import io.github.krosstack.kscope.benchmark.context.ContextSetResult
import io.github.krosstack.kscope.benchmark.context.TaskContextResult

internal object AbsentGoldShare {
    fun restore(set: ContextSetResult): ContextSetResult = set.copy(budgets = set.budgets.map(::budget))

    fun share(task: TaskContextResult): Double {
        val resolved = task.resolvedGoldFiles.size
        val total = resolved + task.excludedMissingFiles.size
        return if (total == 0) 1.0 else resolved.toDouble() / total
    }

    fun scale(scores: ContextScores, share: Double): ContextScores = if (share == 1.0) {
        scores
    } else {
        scores.copy(
            goldContextRecall = scores.goldContextRecall * share,
            fileRecall = scores.fileRecall * share,
            fullFileRecall = scores.fullFileRecall * share,
        )
    }

    private fun budget(result: ContextBudgetResult): ContextBudgetResult =
        ContextAggregates.budget(result.budget, result.tasks.map(::task), result.methods.keys.toList())

    private fun task(result: TaskContextResult): TaskContextResult {
        val share = share(result)
        return result.copy(
            methods = result.methods.mapValues { (_, method) -> method.copy(scores = scale(method.scores, share)) },
        )
    }
}
