package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.hashing.FingerprintBuilder
import io.github.krosstack.kscope.engine.progress.ScanStages
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.spi.BoundaryLinker
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class PendingLink(val linker: BoundaryLinker, val unit: PlannedUnit)

/**
 * Undeclared inputs keep the full workspace chain; declared inputs include registered build model providers.
 * Previous output is removed before linking, so a linker never reads its own stale facts. Afterwards the engine checks
 * that it answered each symbolic reference of its namespaces exactly once.
 */
internal class LinkingStage(
    private val linkers: List<BoundaryLinker>,
    private val session: UpdateSession,
    private val buildModelProducers: Set<String>,
) {
    /** Call before obsolete units are removed, so that the stored output of the linkers is kept until they run. */
    fun reserve() {
        linkers.forEach { session.ledger.keep(UnitKey(it.descriptor.producer, workspace)) }
    }

    /** Call after every non-linker unit has been claimed and produced, so that the fingerprints are the stored ones. */
    fun plan(): List<PendingLink> {
        val inputs = session.ledger.wantedUnits()
        val base = FingerprintBuilder().add(BASE_FORMAT).addAll(inputs.flatMap(::partsOf)).digestHex()
        val planned = mutableMapOf<String, String>()
        var previous = base
        return linkers.mapNotNull { linker ->
            val producer = linker.descriptor.producer
            val chained = FingerprintBuilder().add(producer.id).add(producer.version).add(previous).build()
            val fingerprint = if (linker.inputProducers.isEmpty()) {
                previous = chained.value
                chained
            } else {
                val gated = inputFingerprint(linker, inputs, planned)
                previous = FingerprintBuilder().add(previous).add(gated.value).digestHex()
                gated
            }
            planned[producer.id] = fingerprint.value
            val unit = PlannedUnit(producer, workspace, fingerprint)
            if (session.ledger.claimIfStale(unit)) PendingLink(linker, unit) else null
        }
    }

    fun execute(pending: List<PendingLink>) {
        val units = UnitProgress(session.progress, ScanStages.LINKING, pending.size, "linkers")
        units.advance()
        pending.forEach {
            link(it)
            units.advance(1)
        }
    }

    private fun link(pending: PendingLink) {
        val unit = pending.unit
        val facts = mutableListOf<Fact>()
        session.store.transaction {
            session.store.remove(unit.producer, unit.owner)
            pending.linker.link(ReadOnlyGraph(session.store), FactSink { facts += it.facts })
            session.ledger.commit(
                FactBatch(unit.producer, unit.owner, unit.fingerprint, facts),
                SymbolicReferenceAudit(pending.linker),
            )
        }
    }

    private fun partsOf(unit: PlannedUnit): List<String> = listOf(
        unit.producer.id,
        unit.producer.version,
        unit.owner.kind.name,
        unit.owner.key,
        session.ledger.effectiveFingerprint(unit).value,
    )

    private fun inputFingerprint(linker: BoundaryLinker, inputs: List<PlannedUnit>, planned: Map<String, String>) =
        linker.inputProducers.let { declared ->
            val inputProducers = declared + buildModelProducers
            val later = declared.filter { id -> id !in planned && linkers.any { it.descriptor.producer.id == id } }
            check(later.isEmpty()) {
                "${linker.descriptor.producer.id} reads linkers that do not run before it: $later"
            }
            FingerprintBuilder()
                .add(BASE_FORMAT)
                .add(INPUT_FORMAT)
                .add(linker.descriptor.producer.id)
                .add(linker.descriptor.producer.version)
                .addAll(inputs.filter { it.producer.id in inputProducers }.flatMap(::partsOf))
                .addAll(declared.filter { it in planned }.sorted().flatMap { listOf(it, planned.getValue(it)) })
                .build()
        }

    private val workspace = OwnershipUnit(OwnershipKind.WORKSPACE, WORKSPACE_KEY)

    private class ReadOnlyGraph(graph: GraphReader) : GraphReader by graph

    private companion object {
        const val WORKSPACE_KEY = "workspace"
        const val BASE_FORMAT = "linker-base:4"
        const val INPUT_FORMAT = "linker-inputs:2"
    }
}
