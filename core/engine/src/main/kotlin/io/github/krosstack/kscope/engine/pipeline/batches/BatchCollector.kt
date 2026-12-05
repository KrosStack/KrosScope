package io.github.krosstack.kscope.engine.pipeline.batches

import io.github.krosstack.kscope.engine.pipeline.PlannedUnit
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.FactSink

/** Collects what a capability emits, keeping only batches that name the expected producer and a requested owner. */
internal class BatchCollector(
    private val producer: ProducerRef,
    private val owners: Set<OwnershipUnit>,
    private val onFirstAnswer: (OwnershipUnit) -> Unit = {},
) : FactSink {
    private val factsByOwner = linkedMapOf<OwnershipUnit, MutableList<Fact>>()
    val rejections = mutableListOf<Diagnostic>()
    val answered: Set<OwnershipUnit> get() = factsByOwner.keys

    override fun accept(batch: FactBatch) {
        when {
            batch.producer != producer -> reject(batch, "it names producer ${batch.producer.id}")
            batch.owner !in owners -> reject(batch, "it names an owner that was not requested")
            else -> accept(batch.owner, batch.facts)
        }
    }

    private fun accept(owner: OwnershipUnit, facts: List<Fact>) {
        val first = owner !in factsByOwner
        factsByOwner.getOrPut(owner) { mutableListOf() } += facts
        if (first) onFirstAnswer(owner)
    }

    /**
     * A unit the capability did not answer is stored empty, so that it is not retried until its inputs change. A unit
     * whose answers are diagnostics including an error failed: its diagnostic reason codes are kept, under a
     * fingerprint that no plan produces, so that the next update runs the unit again. Non-diagnostic facts keep a
     * partially successful unit current.
     */
    fun batchFor(unit: PlannedUnit): FactBatch {
        val facts = factsByOwner[unit.owner].orEmpty()
        return FactBatch(unit.producer, unit.owner, if (facts.requiresRetry()) RETRY else unit.fingerprint, facts)
    }

    private fun reject(batch: FactBatch, reason: String) {
        rejections += Diagnostic(
            severity = DiagnosticSeverity.ERROR,
            code = ReasonCode("engine.batch-rejected"),
            message = "A batch from ${producer.id} for ${batch.owner.kind} ${batch.owner.key} was dropped: $reason.",
            location = null,
        )
    }

    companion object {
        val RETRY = Fingerprint("failed")
    }
}

internal fun List<Fact>.requiresRetry(): Boolean = all { it is Fact.OfDiagnostic } && any {
    it is Fact.OfDiagnostic && it.value.severity == DiagnosticSeverity.ERROR
}
