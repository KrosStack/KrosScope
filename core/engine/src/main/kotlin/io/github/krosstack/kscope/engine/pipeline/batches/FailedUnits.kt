package io.github.krosstack.kscope.engine.pipeline.batches

import io.github.krosstack.kscope.engine.FailedUnit
import io.github.krosstack.kscope.engine.pipeline.UnitKey
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.spi.graph.GraphStore

internal object FailedUnits {
    fun read(store: GraphStore): List<FailedUnit> {
        val errors = store.unitErrors().associate { UnitKey(it.unit.producer, it.unit.owner) to it.reasons }
        return store.units().filter { it.fingerprint == BatchCollector.RETRY }.map { unit ->
            val reasons = errors[UnitKey(unit.producer, unit.owner)].orEmpty()
            if (reasons.isEmpty()) {
                FailedUnit(unit.producer, unit.owner)
            } else {
                FailedUnit(unit.producer, unit.owner, reasons)
            }
        }
            .sortedWith(compareBy({ it.producer.id }, { it.owner.kind.name }, { it.owner.key }))
    }

    fun notices(units: List<FailedUnit>): List<Diagnostic> = units.filter { unit ->
        unit.reasons.any { it.value == "engine.retry.reason-unavailable" }
    }.map { unit ->
        Diagnostic(
            DiagnosticSeverity.WARNING,
            unit.reasons.first { it.value == "engine.retry.reason-unavailable" },
            "Stored retry reason is unavailable for ${unit.producer.id} ${unit.owner.kind} ${unit.owner.key}.",
            null,
        )
    }
}
