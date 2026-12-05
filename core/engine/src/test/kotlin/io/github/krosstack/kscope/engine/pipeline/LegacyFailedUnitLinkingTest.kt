package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.AnsweringLinker
import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.hashing.FingerprintBuilder
import io.github.krosstack.kscope.engine.scanningSample
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.CanonicalFacts
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.ReasonCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LegacyFailedUnitLinkingTest {
    private val producer = FlakyReferencingProducer()
    private val gated = object : AnsweringLinker("a-gated") {
        override val inputProducers: Set<String> = setOf(producer.descriptor.producer.id)
    }
    private val ungated = AnsweringLinker("z-ungated", namespaces = emptySet())
    private val registry = coreRegistry(producer, gated, ungated, providers = emptyList())
    private val note = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.INFO, ReasonCode("fake.note"), "note", null),
    )

    @Test
    fun `legacy error plus note recovery reruns gated and ungated linkers once`() {
        scanningSample(registry) { _, engine ->
            seedLegacyFailure(engine)

            val recovered = engine.update()

            assertTrue(recovered.failedUnits.isEmpty())
            assertLinkCalls(2)
            engine.update()
            assertLinkCalls(2)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `legacy units that fail again keep linkers current until inputs change or recovery`() {
        scanningSample(registry) { workspace, engine ->
            seedLegacyFailure(engine)
            producer.failing = true

            assertTrue(engine.update().failedUnits.isNotEmpty())
            assertLinkCalls(2)
            engine.update()
            assertLinkCalls(2)

            workspace.write("app/src/main/kotlin/com/example/app/Main.kt", "found-changed\n")
            engine.update()
            assertLinkCalls(3)

            producer.failing = false
            assertTrue(engine.update().failedUnits.isEmpty())
            assertLinkCalls(4)
            engine.update()
            assertLinkCalls(4)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `stored notes without errors do not retry producers or disturb linkers`() {
        producer.failing = false
        scanningSample(registry) { _, engine ->
            engine.update()
            val batches = engine.store.batches().filter { it.producer == producer.descriptor.producer }
            batches.forEach { engine.store.replace(it.copy(facts = it.facts + note)) }
            producer.failing = true

            assertTrue(engine.update().failedUnits.isEmpty())
            assertLinkCalls(1)
            val expected = CanonicalFacts.sorted(batches.map { it.copy(facts = it.facts + note) })
            assertEquals(expected, producerBatches(engine))
            engine.update()
            assertLinkCalls(1)
        }
    }

    private fun seedLegacyFailure(engine: ScanEngine) {
        producer.failing = false
        engine.update()
        storeLegacyLinkers(engine)
        val error = Fact.OfDiagnostic(
            Diagnostic(DiagnosticSeverity.ERROR, ReasonCode("fake.failed"), "failed", null),
        )
        producerBatches(engine).forEach { engine.store.replace(it.copy(facts = listOf(error, note))) }
    }

    private fun storeLegacyLinkers(engine: ScanEngine) {
        val linkerIds = setOf(gated.descriptor.producer.id, ungated.descriptor.producer.id)
        val inputs = engine.store.batches().filter { it.producer.id !in linkerIds }
            .sortedBy { it.producer == producer.descriptor.producer }
        val gatedInputs = gated.inputProducers + registry.buildModelProviders.map { it.producer.id }
        val gatedFingerprint = FingerprintBuilder().add("linker-base:3").add("linker-inputs:2")
            .add(gated.descriptor.producer.id).add(gated.descriptor.producer.version)
            .addAll(inputs.filter { it.producer.id in gatedInputs }.flatMap(::partsOf)).build()
        val base = FingerprintBuilder().add("linker-base:3").addAll(inputs.flatMap(::partsOf)).digestHex()
        val previous = FingerprintBuilder().add(base).add(gatedFingerprint.value).digestHex()
        val ungatedFingerprint = FingerprintBuilder().add(ungated.descriptor.producer.id)
            .add(ungated.descriptor.producer.version).add(previous).build()
        replaceLinker(engine, gated, gatedFingerprint)
        replaceLinker(engine, ungated, ungatedFingerprint)
    }

    private fun replaceLinker(engine: ScanEngine, linker: AnsweringLinker, fingerprint: Fingerprint) {
        val batch = engine.store.batches().single { it.producer == linker.descriptor.producer }
        engine.store.replace(batch.copy(inputFingerprint = fingerprint, facts = emptyList()))
    }

    private fun partsOf(batch: FactBatch): List<String> = listOf(
        batch.producer.id,
        batch.producer.version,
        batch.owner.kind.name,
        batch.owner.key,
        batch.inputFingerprint.value,
    )

    private fun producerBatches(engine: ScanEngine): List<FactBatch> =
        engine.store.batches().filter { it.producer == producer.descriptor.producer }

    private fun assertLinkCalls(expected: Int) {
        assertEquals(expected, gated.linkCalls)
        assertEquals(expected, ungated.linkCalls)
    }
}
