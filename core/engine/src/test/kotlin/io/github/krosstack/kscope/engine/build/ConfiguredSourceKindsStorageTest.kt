package io.github.krosstack.kscope.engine.build

import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.SourceRootKind
import io.github.krosstack.kscope.spi.SourceRootConfiguration
import kotlin.test.Test
import kotlin.test.assertEquals

class ConfiguredSourceKindsStorageTest {
    @Test
    fun `older stored modules keep their bytes and have no configured kinds`() {
        val encoded = KscopeJson.encodeToString(Module.serializer(), Samples.module)
        val decoded = KscopeJson.decodeFromString(Module.serializer(), encoded)
        assertEquals(encoded, KscopeJson.encodeToString(Module.serializer(), decoded))
        assertEquals(emptyList(), SourceRootConfiguration.configuredKinds(decoded, "commonMain"))
    }

    @Test
    fun `configured kinds survive build model facts and reopening the existing store`() {
        TestWorkspace().use { workspace ->
            val module = Samples.module.copy(
                attributes = SourceRootConfiguration.attributes(
                    mapOf("commonMain" to listOf(SourceRootKind("aidl"))),
                ),
            )
            val model = BuildModelCodec.empty.copy(modules = listOf(module), sourceSets = listOf(Samples.sourceSet))
            val batch = FactBatch(
                ProducerRef("test", "1"),
                OwnershipUnit(OwnershipKind.REPOSITORY, "test"),
                Fingerprint("model"),
                BuildModelCodec.toFacts(model, emptyList()),
            )
            workspace.engine().use { engine -> engine.store.replace(batch) }
            workspace.engine().use { engine ->
                val facts = checkNotNull(engine.store.batch(batch.producer, batch.owner)).facts
                assertEquals(model, BuildModelCodec.fromFacts(facts))
                val stored = facts.filterIsInstance<Fact.OfModule>().single().value
                assertEquals(
                    listOf(SourceRootKind("aidl")),
                    SourceRootConfiguration.configuredKinds(stored, "commonMain"),
                )
            }
        }
    }
}
