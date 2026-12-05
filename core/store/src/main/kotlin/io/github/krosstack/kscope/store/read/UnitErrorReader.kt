package io.github.krosstack.kscope.store.read

import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.graph.StoredUnit
import io.github.krosstack.kscope.spi.graph.StoredUnitErrors
import io.github.krosstack.kscope.spi.graph.UnitErrors
import io.github.krosstack.kscope.store.codec.Wires
import io.github.krosstack.kscope.store.sqlite.Database
import io.github.krosstack.kscope.store.table.DiagnosticTable
import io.github.krosstack.kscope.store.table.FactTables

private class UnitErrorRow(val unit: StoredUnit, val reason: ReasonCode, val diagnosticsOnly: Boolean)

internal class UnitErrorReader(private val database: Database) : UnitErrors {
    override fun unitErrors(): List<StoredUnitErrors> = rows().groupBy { it.unit }.map { (unit, rows) ->
        StoredUnitErrors(unit, rows.map { it.reason }.distinct().sortedBy { it.value }, rows.first().diagnosticsOnly)
    }.sortedWith(
        compareBy(
            { it.unit.producer.id },
            { it.unit.producer.version },
            { it.unit.owner.kind.name },
            { it.unit.owner.key },
        ),
    )

    private fun rows(): List<UnitErrorRow> = database.query(
        "SELECT DISTINCT p.name, p.version, u.kind, u.key, u.fingerprint, d.code, ($diagnosticsOnly) " +
            "FROM owner_unit u JOIN producer p ON p.id = u.producer " +
            "JOIN diagnostic d ON d.unit = u.id WHERE d.severity = ?",
        listOf(Wires.diagnosticSeverity.nameOf(DiagnosticSeverity.ERROR)),
    ) { cursor ->
        UnitErrorRow(
            StoredUnit(
                ProducerRef(cursor.text(), cursor.text()),
                OwnershipUnit(Wires.ownershipKind.valueOf(cursor.text()), cursor.text()),
                Fingerprint(cursor.text()),
            ),
            ReasonCode(cursor.text()),
            cursor.long() != 0L,
        )
    }

    private companion object {
        val diagnosticsOnly = FactTables.all.filterNot { it == DiagnosticTable }.joinToString(" AND ") {
            "NOT EXISTS (SELECT 1 FROM ${it.spec.name} f WHERE f.unit = u.id)"
        }
    }
}
