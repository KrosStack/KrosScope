package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.pipeline.batches.BatchCollector
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.RepositoryCheckout
import io.github.krosstack.kscope.spi.SynthesisResult
import io.github.krosstack.kscope.spi.SyntheticSource
import io.github.krosstack.kscope.spi.WorkspaceFiles

/** Runs one capability over its units and stores the results of the units that must be stored. */
internal class CapabilityRunner(
    private val session: UpdateSession,
    private val model: ResolvedBuildModel,
    private val files: WorkspaceFiles,
    private val artifacts: List<Artifact>,
    private val checkouts: List<RepositoryCheckout>,
) {
    fun <T> run(
        job: CapabilityJob,
        synthetic: List<SyntheticSource>,
        progress: UnitProgress? = null,
        action: (ProduceRequest, FactSink) -> T,
    ): T {
        val (result, collector) = collect(job, synthetic, progress, action)
        commit(job, collector, emptySet())
        return result
    }

    fun synthesize(job: CapabilityJob, action: (ProduceRequest, FactSink) -> SynthesisResult): SynthesisResult {
        val (result, collector) = collect(job, emptyList(), null, action)
        val owners = job.requested.map { it.unit.owner }.toSet()
        require(result.incompleteOwners.all { it in owners })
        require(result.sourcesByOwner.keys.all { it in owners })
        commit(job, collector, result.incompleteOwners)
        return result
    }

    private fun <T> collect(
        job: CapabilityJob,
        synthetic: List<SyntheticSource>,
        progress: UnitProgress?,
        action: (ProduceRequest, FactSink) -> T,
    ): Pair<T, BatchCollector> {
        val stored = job.store.mapTo(mutableSetOf()) { it.owner }
        val collector = BatchCollector(job.producer, job.requested.map { it.unit.owner }.toSet()) { owner ->
            if (owner in stored) progress?.advance(1)
        }
        val request = ProduceRequest(
            job.requested.map { it.analysis },
            job.modelIn(model.model),
            files,
            synthetic,
            model.classpaths,
            job.artifactsIn(artifacts),
            checkouts.checkoutOf(job),
        )
        val result = action(request, collector)
        progress?.advance(stored.count { it !in collector.answered })
        session.notices += collector.rejections
        return result to collector
    }

    private fun commit(job: CapabilityJob, collector: BatchCollector, incomplete: Set<OwnershipUnit>) {
        session.store.transaction {
            job.requested.map { it.unit }.filter { it.owner in incomplete }.forEach {
                session.ledger.commitIncomplete(collector.batchFor(it))
            }
            job.store.filter { it.owner !in incomplete }.forEach { session.ledger.commit(collector.batchFor(it)) }
        }
    }
}

private fun List<RepositoryCheckout>.checkoutOf(job: CapabilityJob): RepositoryCheckout? {
    val repository = job.confinedTo?.value ?: job.requested.map { it.unit.owner }
        .filter { it.kind == OwnershipKind.REPOSITORY }.map { it.key }.distinct().singleOrNull()
    return firstOrNull { it.repository.id.value == repository } ?: firstOrNull()
}
