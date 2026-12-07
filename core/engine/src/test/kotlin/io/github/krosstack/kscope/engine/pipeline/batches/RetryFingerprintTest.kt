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
import io.github.krosstack.kscope.store.SqliteGraphStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RetryFingerprintTest {
    private val unit = PlannedUnit(
        ProducerRef("test", "1"),
        OwnershipUnit(OwnershipKind.ARTIFACT, "test:Main.kt"),
        Fingerprint("current"),
    )
    private val error = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.ERROR, ReasonCode("test.failure"), "failed", null),
    )
    private val note = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.INFO, ReasonCode("test.note"), "note", null),
    )

    @Test
    fun `stored errors have the failed fingerprint before and after failing again and recover normally`() {
        listOf(listOf(error), listOf(error, note)).forEach { facts ->
            SqliteGraphStore.inMemory().use { store ->
                val batch = FactBatch(unit.producer, unit.owner, unit.fingerprint, facts)
                store.replace(batch)
                val ledger = UnitLedger(store, setOf(unit.producer))
                assertTrue(ledger.claimIfStale(unit))
                assertEquals(Fingerprint("failed:current"), ledger.effectiveFingerprint(unit))

                ledger.commit(batch)
                assertEquals(Fingerprint("failed:current"), ledger.effectiveFingerprint(unit))
                val changed = unit.copy(fingerprint = Fingerprint("changed"))
                ledger.commit(batch.copy(inputFingerprint = changed.fingerprint))
                assertEquals(Fingerprint("failed:changed"), ledger.effectiveFingerprint(changed))

                ledger.commit(batch.copy(inputFingerprint = changed.fingerprint, facts = listOf(note)))
                assertEquals(changed.fingerprint, ledger.effectiveFingerprint(changed))
            }
        }
    }

    @Test
    fun `empty and note only units keep their normal fingerprint`() {
        listOf(emptyList(), listOf(note)).forEach { facts ->
            SqliteGraphStore.inMemory().use { store ->
                val batch = FactBatch(unit.producer, unit.owner, unit.fingerprint, facts)
                store.replace(batch)
                val ledger = UnitLedger(store, setOf(unit.producer))
                assertFalse(ledger.claimIfStale(unit))
                assertEquals(unit.fingerprint, ledger.effectiveFingerprint(unit))
                ledger.commit(batch)
                assertEquals(unit.fingerprint, ledger.effectiveFingerprint(unit))
            }
        }
    }

    @Test
    fun `non analyzer units keep diagnostic errors current before and after committing`() {
        SqliteGraphStore.inMemory().use { store ->
            val batch = FactBatch(unit.producer, unit.owner, unit.fingerprint, listOf(error, note))
            store.replace(batch)
            val ledger = UnitLedger(store)
            assertFalse(ledger.claimIfStale(unit))
            assertEquals(unit.fingerprint, ledger.effectiveFingerprint(unit))
            ledger.commit(batch)
            assertEquals(unit.fingerprint, ledger.effectiveFingerprint(unit))
            assertFalse(ledger.claimIfStale(unit))
        }
    }
}
