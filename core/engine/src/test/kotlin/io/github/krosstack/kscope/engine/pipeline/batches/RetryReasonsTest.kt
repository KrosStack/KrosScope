package io.github.krosstack.kscope.engine.pipeline.batches

import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.pipeline.PlannedUnit
import io.github.krosstack.kscope.engine.pipeline.UnitLedger
import io.github.krosstack.kscope.engine.store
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RetryReasonsTest {
    private val unit = PlannedUnit(
        ProducerRef("test", "1"),
        OwnershipUnit(OwnershipKind.ARTIFACT, "test:Main.kt"),
        Fingerprint("current"),
    )

    private fun error(code: String, message: String = "same message") = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.ERROR, ReasonCode(code), message, null),
    )

    private fun batch(facts: List<Fact>): FactBatch {
        val collector = BatchCollector(unit.producer, setOf(unit.owner))
        collector.accept(FactBatch(unit.producer, unit.owner, Fingerprint("ignored"), facts))
        return collector.batchFor(unit)
    }

    @Test
    fun `retry reasons preserve distinct read and analyzer codes sorted and deduplicated`() {
        TestWorkspace().use { workspace ->
            workspace.engine().use { engine ->
                engine.store.replace(batch(listOf(error("test.read"), error("test.analyzer"), error("test.read"))))
                assertEquals(
                    listOf(ReasonCode("test.analyzer"), ReasonCode("test.read")),
                    FailedUnits.read(engine.store).single().reasons,
                )
            }
        }
    }

    @Test
    fun `legacy failed fingerprint remains stale and reports unavailable reasons without guessing`() {
        TestWorkspace().use { workspace ->
            workspace.engine().use { engine ->
                engine.store.replace(FactBatch(unit.producer, unit.owner, Fingerprint("failed"), emptyList()))
                assertTrue(UnitLedger(engine.store, setOf(unit.producer)).claimIfStale(unit))
                assertEquals(
                    "engine.retry.reason-unavailable",
                    FailedUnits.notices(FailedUnits.read(engine.store))
                        .single().code.value,
                )
                assertEquals(
                    listOf(ReasonCode("engine.retry.reason-unavailable")),
                    FailedUnits.read(engine.store).single().reasons,
                )
            }
        }
    }

    @Test
    fun `legacy error plus note batches stored as current are planned again`() {
        TestWorkspace().use { workspace ->
            workspace.engine().use { engine ->
                val note = Fact.OfDiagnostic(
                    Diagnostic(DiagnosticSeverity.INFO, ReasonCode("test.info"), "note", null),
                )
                engine.store.replace(
                    FactBatch(
                        unit.producer,
                        unit.owner,
                        unit.fingerprint,
                        listOf(error("test.read"), note),
                    ),
                )
                assertTrue(UnitLedger(engine.store, setOf(unit.producer)).claimIfStale(unit))
            }
        }
    }

    @Test
    fun `retrying a legacy incomplete batch does not count a skipped unit`() {
        TestWorkspace().use { workspace ->
            workspace.engine().use { engine ->
                engine.store.replace(FactBatch(unit.producer, unit.owner, unit.fingerprint, listOf(error("test.read"))))
                val ledger = UnitLedger(engine.store, setOf(unit.producer))
                assertTrue(ledger.claimIfStale(unit))
                ledger.commitIncomplete(FactBatch(unit.producer, unit.owner, unit.fingerprint, emptyList()))
                assertEquals(0, ledger.skipped)
            }
        }
    }

    @Test
    fun `an incomplete owner with no producer diagnostic records the known synthesis reason`() {
        TestWorkspace().use { workspace ->
            workspace.engine().use { engine ->
                val ledger = UnitLedger(engine.store, setOf(unit.producer))
                ledger.claimIfStale(unit)
                ledger.commitIncomplete(FactBatch(unit.producer, unit.owner, unit.fingerprint, emptyList()))
                assertEquals(
                    listOf(ReasonCode("engine.synthesis.incomplete")),
                    FailedUnits.read(engine.store).single().reasons,
                )
            }
        }
    }

    @Test
    fun `errors alongside useful facts remain current`() {
        val result = batch(listOf(error("test.analyzer"), Fact.OfSymbol(Samples.symbol)))
        assertEquals(unit.fingerprint, result.inputFingerprint)
    }

    @Test
    fun `empty and info only answers remain current`() {
        val note = Fact.OfDiagnostic(Diagnostic(DiagnosticSeverity.INFO, ReasonCode("test.info"), "note", null))
        assertEquals(
            listOf(unit.fingerprint, unit.fingerprint),
            listOf(batch(emptyList()), batch(listOf(note)))
                .map { it.inputFingerprint },
        )
    }
}
