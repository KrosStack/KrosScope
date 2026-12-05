package io.github.krosstack.kscope.engine.pipeline.scopes

import io.github.krosstack.kscope.engine.AnsweringLinker
import io.github.krosstack.kscope.engine.ReferencingProducer
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.build.BuildModelFingerprint
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolicReference
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.model.answerKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class VariantFreshnessTest {
    @Test
    fun `changing only build variants replaces stale stamps and settles on the next update`() {
        variantWorkspace().use { workspace ->
            val registry = coreRegistry(
                ReferencingProducer("references"),
                AnsweringLinker("answers"),
                providers = listOf(VariantModelProvider()),
            )
            workspace.engine(registry).use { engine ->
                engine.update()
                val before = engine.store.batches()
                val source = engine.graph().artifacts().single { it.sourceSet != null }
                assertEquals(VariantId("debug"), engine.graph().symbolicReferences("fake.ns").single().scope.variant)
                assertEquals(
                    VariantId("debug"),
                    before.flatMap { it.facts }
                        .filterIsInstance<Fact.OfRelationship>().first().value.scope.variant,
                )
                assertEquals(0, engine.update().unitsProduced)
                workspace.write("build.gradle.kts", "freeDebug,paidDebug")
                engine.update()
                val after = engine.store.batches()
                assertNotEquals(before, after)
                assertEquals(source, engine.graph().artifact(source.ref))
                assertEquals(null, engine.graph().symbolicReferences("fake.ns").single().scope.variant)
                assertEquals(2, after.flatMap { it.facts }.filterIsInstance<Fact.OfRelationship>().size)
                assertTrue(
                    after.flatMap { it.facts }.filterIsInstance<Fact.OfRelationship>()
                        .all { it.value.scope.variant == null },
                )
                assertEquals(0, engine.update().unitsProduced)
                workspace.write("build.gradle.kts", "freeDebug")
                engine.update()
                assertEquals(
                    VariantId("freeDebug"),
                    engine.graph().symbolicReferences("fake.ns").single().scope.variant,
                )
                engine.assertMatchesRebuild()
            }
        }
    }

    @Test
    fun `the linker audit stamps a newly constructed answer before comparing the whole scope`() {
        variantWorkspace().use { workspace ->
            val linker = object : AnsweringLinker("answers") {
                override fun answersTo(reference: SymbolicReference) =
                    super.answersTo(reference).map { it.copy(scope = Scope(sourceSet = it.scope.sourceSet)) }
            }
            val registry = coreRegistry(
                ReferencingProducer("references"),
                linker,
                providers = listOf(VariantModelProvider()),
            )
            workspace.engine(registry).use { engine ->
                val report = engine.update()
                val reference = engine.graph().symbolicReferences("fake.ns").single()
                val answer = engine.store.batches().single { it.producer.id == "answers" }.facts
                    .filterIsInstance<Fact.OfRelationship>().single().value
                assertEquals(VariantId("debug"), reference.scope.variant)
                assertEquals(reference.answerKey(), answer.answerKey())
                assertTrue(report.diagnostics.none { it.code.value.startsWith("engine.symbolic-reference") })
                assertEquals(0, engine.update().unitsProduced)
            }
        }
    }

    @Test
    fun `an unversioned cached build model is stamped without any file changes`() {
        variantWorkspace().use { workspace ->
            val provider = VariantModelProvider()
            workspace.engine(coreRegistry(providers = listOf(provider))).use { engine ->
                engine.update()
                val batch = engine.store.batches().single { it.producer == provider.producer }
                val repository = engine.graph().structure().repositories.single()
                val fingerprint = BuildModelFingerprint(repository.id).of(provider, engine.graph().artifacts())
                val scope = Scope(sourceSet = engine.graph().structure().sourceSets.single().id)
                val facts = batch.facts.map { fact ->
                    when (fact) {
                        is Fact.OfRelationship -> Fact.OfRelationship(fact.value.copy(scope = scope))
                        is Fact.OfSymbolicReference -> Fact.OfSymbolicReference(fact.value.copy(scope = scope))
                        else -> fact
                    }
                }
                engine.store.replace(batch.copy(inputFingerprint = fingerprint, facts = facts))
                assertEquals(1, engine.update().unitsProduced)
                assertEquals(batch, engine.store.batch(batch.producer, batch.owner))
                assertEquals(0, engine.update().unitsProduced)
            }
        }
    }

    private fun variantWorkspace(): TestWorkspace = TestWorkspace().apply {
        write("settings.gradle.kts", "")
        write("build.gradle.kts", "debug")
        write("src/debug/kotlin/Example.kt", "found")
    }
}
