package io.github.krosstack.kscope.analyzer.kotlin.planning

import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerConcurrency
import io.github.krosstack.kscope.spi.worker.WorkerModule

internal class AnalysisWorkerPlanner(
    private val concurrency: WorkerConcurrency,
    private val sharding: AnalysisSharding = AnalysisSharding(),
) {
    fun plan(plan: AnalysisPlan, weightOf: (WorkerModule) -> Long): List<AnalysisShard> {
        var shards = split(plan, weightOf, concurrency.workers)
        while (shards.size > 1 && !concurrency.fits(shards.map { it.heap })) {
            shards = split(plan, weightOf, shards.size - 1)
        }
        return shards
    }

    private fun split(plan: AnalysisPlan, weightOf: (WorkerModule) -> Long, count: Int): List<AnalysisShard> =
        sharding.split(plan, weightOf, count).map { modules ->
            AnalysisShard(modules, concurrency.heap.forSourceBytes(modules.sumOf(weightOf)))
        }
}

internal class AnalysisShard(val modules: List<WorkerModule>, val heap: String)
