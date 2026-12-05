package io.github.krosstack.kscope.engine.pipeline.scopes

import io.github.krosstack.kscope.engine.AnsweringLinker
import io.github.krosstack.kscope.engine.pipeline.SymbolicReferenceAudit
import io.github.krosstack.kscope.engine.pipeline.UnitLedger
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.model.answerKey
import io.github.krosstack.kscope.store.SqliteGraphStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VariantScopesTest {
    @Test
    fun `every producer stamps all scoped facts from the same source set rule`() {
        val sourceSets = listOf(
            sourceSet("main", "debug", "release"),
            sourceSet("debug", "debug"),
            sourceSet("freeDebug", "freeDebug"),
            sourceSet("free", "freeDebug", "freeRelease"),
            sourceSet("test", "debug", "release"),
            sourceSet("none"),
        )
        SqliteGraphStore.inMemory().use { store ->
            val ledger = UnitLedger(store)
            ledger.commit(Samples.batch.copy(facts = sourceSets.map { Fact.OfSourceSet(it) }))
            listOf("kotlin", "android.resources", "gradle").forEach { producer ->
                sourceSets.forEach { sourceSet ->
                    val batch = batch(producer, Scope(sourceSet = sourceSet.id))
                    ledger.commit(batch)
                    val stored = checkNotNull(store.batch(batch.producer, batch.owner))
                    assertEquals(3, stored.facts.size)
                    val expected = sourceSet.variants.singleOrNull()
                    assertEquals(List(3) { expected }, stored.facts.map { scopeOf(it).variant })
                }
            }
        }
    }

    @Test
    fun `an explicit variant and the target are preserved while missing variants are filled`() {
        val sourceSet = sourceSet("debug", "debug")
        SqliteGraphStore.inMemory().use { store ->
            val ledger = UnitLedger(store)
            val explicit = Scope(sourceSet.id, Samples.targetId, VariantId("explicit"))
            val inferred = Scope(sourceSet.id, Samples.targetId)
            val facts = listOf(Fact.OfSourceSet(sourceSet)) + scopedFacts(explicit) + scopedFacts(inferred)
                .filterNot { it is Fact.OfSymbol }
            ledger.commit(Samples.batch.copy(facts = facts))
            val scopes = checkNotNull(store.batch(Samples.producer, Samples.owner)).facts
                .filterNot { it is Fact.OfSourceSet }.map(::scopeOf)
            assertEquals(3, scopes.count { it == explicit })
            assertEquals(2, scopes.count { it == inferred.copy(variant = VariantId("debug")) })
        }
    }

    @Test
    fun `a reference and its answer retain one matching identity after a store round trip`() {
        val sourceSet = sourceSet("debug", "debug")
        val reference = Samples.symbolicReference.copy(scope = Scope(sourceSet.id))
        val facts = listOf(
            Fact.OfSourceSet(sourceSet),
            Fact.OfSymbolicReference(reference),
            Fact.OfRelationship(reference.answeredBy(Samples.resolutions.first())),
        )
        SqliteGraphStore.inMemory().use { store ->
            val ledger = UnitLedger(store)
            val batch = Samples.batch.copy(facts = facts)
            ledger.commit(batch)
            ledger.commit(batch)
            val stored = checkNotNull(store.batch(batch.producer, batch.owner))
            val stamped = store.symbolicReferences().single()
            val answer = stored.facts.filterIsInstance<Fact.OfRelationship>().single().value
            assertEquals(VariantId("debug"), stamped.scope.variant)
            assertEquals(stamped.answerKey(), answer.answerKey())
            val linker = AnsweringLinker("audit", setOf(reference.namespace))
            assertTrue(SymbolicReferenceAudit(linker).findings(store, stored.facts).isEmpty())
            assertEquals(1, store.units().size)
            assertEquals(3, stored.facts.size)
        }
    }

    private fun sourceSet(name: String, vararg variants: String): SourceSet = Samples.sourceSet.copy(
        id = SourceSetId(name),
        name = name,
        variants = variants.map(::VariantId),
    )

    private fun batch(producer: String, scope: Scope) = Samples.batch.copy(
        producer = Samples.producer.copy(id = producer),
        owner = Samples.owner.copy(key = checkNotNull(scope.sourceSet).value),
        facts = scopedFacts(scope),
    )

    private fun scopedFacts(scope: Scope): List<Fact> = listOf(
        Fact.OfSymbol(Samples.symbol.copy(scope = scope)),
        Fact.OfRelationship(Samples.relationship.copy(scope = scope)),
        Fact.OfSymbolicReference(Samples.symbolicReference.copy(scope = scope)),
    )

    private fun scopeOf(fact: Fact): Scope = when (fact) {
        is Fact.OfSymbol -> fact.value.scope
        is Fact.OfRelationship -> fact.value.scope
        is Fact.OfSymbolicReference -> fact.value.scope
        else -> error("Expected a scoped fact")
    }
}
