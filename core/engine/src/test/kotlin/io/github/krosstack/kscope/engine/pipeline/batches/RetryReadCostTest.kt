package io.github.krosstack.kscope.engine.pipeline.batches

import io.github.krosstack.kscope.engine.pipeline.PlannedUnit
import io.github.krosstack.kscope.engine.pipeline.UnitLedger
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.store.SqliteGraphStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RetryReadCostTest {
    @Test
    fun `legacy retry detection does not read each unchanged batch`() {
        SqliteGraphStore.inMemory().use { backing ->
            val units = List(100) { index -> unit("unchanged-$index") }
            units.forEach { backing.replace(it.batch(emptyList())) }
            val failed = unit("legacy-error")
            backing.replace(failed.batch(listOf(error)))
            val useful = unit("useful-error")
            backing.replace(useful.batch(listOf(error, Fact.OfSymbol(Samples.symbol))))
            val store = BatchReadCounter(backing)
            val ledger = UnitLedger(store, setOf(failed.producer))
            units.forEach { assertFalse(ledger.claimIfStale(it)) }
            assertFalse(ledger.claimIfStale(useful))
            assertTrue(ledger.claimIfStale(failed))
            assertEquals(101, ledger.skipped)
            assertEquals(0, store.batchReads)
            assertEquals(0, store.fullReads)
            assertEquals(1, store.errorReads)
        }
    }

    @Test
    fun `reporting retry reasons does not fetch complete failed batches`() {
        SqliteGraphStore.inMemory().use { backing ->
            val units = List(100) { index -> unit("failed-$index") }
            units.forEach {
                backing.replace(it.batch(listOf(error)).copy(inputFingerprint = BatchCollector.RETRY))
            }
            val store = BatchReadCounter(backing)
            val failures = FailedUnits.read(store)
            assertEquals(100, failures.size)
            assertTrue(failures.all { it.reasons == listOf(ReasonCode("test.failure")) })
            assertEquals(0, store.batchReads)
            assertEquals(0, store.fullReads)
            assertEquals(1, store.errorReads)
        }
    }

    @Test
    fun `committing successful output invalidates the remembered retry candidate`() {
        SqliteGraphStore.inMemory().use { store ->
            val unit = unit("legacy-error")
            store.replace(unit.batch(listOf(error)))
            val ledger = UnitLedger(store, setOf(unit.producer))
            assertFalse(ledger.isCurrent(unit))
            ledger.commit(unit.batch(emptyList()))
            assertTrue(ledger.isCurrent(unit))
            ledger.commit(unit.batch(listOf(error)))
            assertFalse(ledger.isCurrent(unit))
        }
    }

    private fun unit(key: String) = PlannedUnit(
        ProducerRef("test", "1"),
        OwnershipUnit(OwnershipKind.ARTIFACT, key),
        Fingerprint("current"),
    )

    private fun PlannedUnit.batch(facts: List<Fact>) = FactBatch(producer, owner, fingerprint, facts)

    private val error = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.ERROR, ReasonCode("test.failure"), "failed", null),
    )
}
