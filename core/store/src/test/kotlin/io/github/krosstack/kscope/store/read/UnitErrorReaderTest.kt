package io.github.krosstack.kscope.store.read

import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.spi.graph.StoredUnitErrors
import io.github.krosstack.kscope.store.Builders
import io.github.krosstack.kscope.store.SqliteGraphStore
import io.github.krosstack.kscope.store.TempDirectory
import io.github.krosstack.kscope.store.openedStore
import io.github.krosstack.kscope.store.stored
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class UnitErrorReaderTest {
    @Test
    fun `error units retain complete identity and sorted distinct reason codes after reopening`() {
        TempDirectory().use { directory ->
            val first = Builders.batch("same", listOf(error("z"), error("a"), error("z"), note))
            val version = first.copy(producer = ProducerRef(first.producer.id, "2"), facts = listOf(error("version")))
            val producer = first.copy(producer = ProducerRef("other", "1"), facts = listOf(error("producer")))
            val kind = first.copy(owner = first.owner.copy(kind = OwnershipKind.MODULE), facts = listOf(error("kind")))
            val file = directory.path.resolve("index.db")
            openedStore(file).use { store ->
                listOf(first, version, producer, kind).forEach(store::replace)
                store.replace(Builders.batch("empty", emptyList()))
                store.replace(Builders.batch("notes", listOf(note, Fact.OfDiagnostic(Samples.diagnostic))))
            }
            openedStore(file).use { store ->
                assertEquals(
                    listOf(
                        StoredUnitErrors(producer.stored(), listOf(ReasonCode("producer")), true),
                        StoredUnitErrors(first.stored(), listOf(ReasonCode("a"), ReasonCode("z")), true),
                        StoredUnitErrors(kind.stored(), listOf(ReasonCode("kind")), true),
                        StoredUnitErrors(version.stored(), listOf(ReasonCode("version")), true),
                    ),
                    store.unitErrors(),
                )
            }
        }
    }

    @Test
    fun `every non diagnostic fact kind prevents an error unit from being diagnostic only`() {
        for (fact in Samples.facts.filterNot { it is Fact.OfDiagnostic }) {
            SqliteGraphStore.inMemory().use { store ->
                store.replace(Builders.batch("useful", listOf(error("failed"), fact)))
                val unit = store.unitErrors().single()
                assertEquals(listOf(ReasonCode("failed")), unit.reasons)
                assertFalse(unit.diagnosticsOnly)
            }
        }
    }

    @Test
    fun `replacing and removing units updates the error query`() {
        SqliteGraphStore.inMemory().use { store ->
            val batch = Builders.batch("unit", listOf(error("failed")))
            store.replace(batch)
            assertEquals(1, store.unitErrors().size)
            store.replace(batch.copy(facts = listOf(note)))
            assertEquals(emptyList(), store.unitErrors())
            store.replace(batch)
            store.remove(batch.producer, batch.owner)
            assertEquals(emptyList(), store.unitErrors())
        }
    }

    private fun error(code: String) = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.ERROR, ReasonCode(code), "failed", null),
    )

    private val note = Fact.OfDiagnostic(Diagnostic(DiagnosticSeverity.INFO, ReasonCode("info"), "note", null))
}
