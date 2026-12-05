package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.pipeline.batches.BatchCollector
import io.github.krosstack.kscope.engine.pipeline.batches.requiresRetry
import io.github.krosstack.kscope.engine.pipeline.scopes.VariantScopes
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.graph.GraphStore

/**
 * Tracks wanted units and their fingerprints. Stored diagnostic errors retry only producers in [retryableProducers].
 */
internal class UnitLedger(
    private val store: GraphStore,
    private val retryableProducers: Set<ProducerRef> = emptySet(),
) {
    private val variantScopes = VariantScopes(store.structure().sourceSets)
    private val stored: Map<UnitKey, Fingerprint> =
        store.units().associate { UnitKey(it.producer, it.owner) to it.fingerprint }
    private val wanted = linkedMapOf<UnitKey, PlannedUnit>()
    private val committed = mutableMapOf<UnitKey, Fingerprint>()
    private val kept = mutableSetOf<UnitKey>()
    private val retryCandidates = store.unitErrors().filter {
        it.diagnosticsOnly &&
            it.unit.producer in retryableProducers
    }
        .map { UnitKey(it.unit.producer, it.unit.owner) }.toMutableSet()

    var produced = 0
        private set
    var skipped = 0
        private set
    var removed = 0
        private set

    fun isCurrent(unit: PlannedUnit): Boolean = stored[unit.key] == unit.fingerprint &&
        unit.key !in retryCandidates

    /** Registers the unit as wanted. Returns true when it must be produced; a current unit counts as skipped. */
    fun claimIfStale(unit: PlannedUnit): Boolean {
        wanted[unit.key] = unit
        val stale = !isCurrent(unit)
        if (!stale) skipped++
        return stale
    }

    fun commit(batch: FactBatch, audit: SymbolicReferenceAudit? = null) {
        val facts = variantScopes.stamp(batch.facts)
        val findings = audit?.findings(store, facts).orEmpty()
        store.replace(batch.copy(facts = facts + findings))
        val key = UnitKey(batch.producer, batch.owner)
        committed[key] = batch.inputFingerprint
        if (batch.producer in retryableProducers && batch.facts.requiresRetry()) {
            retryCandidates += key
        } else {
            retryCandidates -= key
        }
        produced++
    }

    fun commitIncomplete(batch: FactBatch) {
        val previous = store.batch(batch.producer, batch.owner)
        val retained = previous?.facts.orEmpty().filterNot { it.isError() }
        val errors = batch.facts.filter { it.isError() }.ifEmpty {
            listOf(
                Fact.OfDiagnostic(
                    Diagnostic(
                        DiagnosticSeverity.ERROR,
                        ReasonCode("engine.synthesis.incomplete"),
                        "The synthesizer reported this owner incomplete without an error diagnostic.",
                        null,
                    ),
                ),
            )
        }
        val key = UnitKey(batch.producer, batch.owner)
        if (wanted[key]?.let(::isCurrent) == true) skipped--
        commit(batch.copy(inputFingerprint = BatchCollector.RETRY, facts = retained + errors))
    }

    private fun Fact.isError() = this is Fact.OfDiagnostic && value.severity == DiagnosticSeverity.ERROR

    /**
     * What the unit was stored under in this update, or its planned fingerprint when it is current or not yet run. A
     * unit stored as failed or requiring retry also carries its planned fingerprint, so that failing again on other
     * inputs is a change.
     */
    fun effectiveFingerprint(unit: PlannedUnit): Fingerprint {
        val fingerprint = committed[unit.key] ?: unit.fingerprint
        return if (fingerprint == BatchCollector.RETRY || unit.key in retryCandidates) {
            Fingerprint("${BatchCollector.RETRY.value}:${unit.fingerprint.value}")
        } else {
            fingerprint
        }
    }

    /** Keeps the stored unit through [removeUnwanted] although it is not claimed yet. */
    fun keep(key: UnitKey) {
        kept += key
    }

    fun wantedUnits(): List<PlannedUnit> = wanted.values.toList()

    fun removeUnwanted() {
        val unwanted = store.units().filter {
            val key = UnitKey(it.producer, it.owner)
            key !in wanted && key !in kept
        }
        store.transaction { unwanted.forEach { store.remove(it.producer, it.owner) } }
        removed += unwanted.size
    }
}
