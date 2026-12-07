package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.AnsweringLinker
import io.github.krosstack.kscope.engine.RecordingLinker
import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.ReferencingProducer
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.buildScript
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.hashing.FingerprintBuilder
import io.github.krosstack.kscope.engine.scanningSample
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.ArtifactCategory
import io.github.krosstack.kscope.model.ArtifactType
import io.github.krosstack.kscope.model.FactBatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GatedLinkingTest {
    private val mainFile = "app/src/main/kotlin/com/example/app/Main.kt"
    private val unrelatedFile = "app/src/main/java/com/example/app/Unrelated.java"
    private val javaSource = ArtifactType("java.source", ArtifactCategory.SOURCE)

    @Test
    fun `a gated linker skips an unrelated change while ungated linkers on either side run`() {
        val gated = gatedLinker("referencing")
        val before = RecordingLinker("a-before")
        val after = RecordingLinker("z-after")
        val registry = coreRegistry(
            ReferencingProducer("referencing"),
            RecordingProducer("unrelated", javaSource),
            before,
            gated,
            after,
        )
        scanningSample(registry) { workspace, engine ->
            workspace.write(unrelatedFile, "class Unrelated {}\n")
            engine.update()
            engine.assertMatchesRebuild()
            val calls = gated.linkCalls
            val beforeCalls = before.linkCalls
            val afterCalls = after.linkCalls

            workspace.write(unrelatedFile, "class Unrelated { int value; }\n")
            engine.update()

            assertEquals(calls, gated.linkCalls)
            assertEquals(beforeCalls + 1, before.linkCalls)
            assertEquals(afterCalls + 1, after.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `a gated linker runs when an input changes and skips the unchanged update`() {
        val gated = gatedLinker("referencing")
        scanningSample(coreRegistry(ReferencingProducer("referencing"), gated)) { workspace, engine ->
            engine.update()
            engine.assertMatchesRebuild()
            val calls = gated.linkCalls

            workspace.write(mainFile, "found-changed\n")
            engine.update()
            assertEquals(calls + 1, gated.linkCalls)
            engine.assertMatchesRebuild()
            val currentCalls = gated.linkCalls

            engine.update()
            assertEquals(currentCalls, gated.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `a changed gated declaration invalidates a later ungated linker`() {
        var inputs = setOf("referencing")
        val gated = object : AnsweringLinker("m-gated") {
            override val inputProducers: Set<String> get() = inputs
        }
        val after = RecordingLinker("z-after")
        val registry = coreRegistry(
            ReferencingProducer("referencing"),
            RecordingProducer("unrelated", buildScript),
            gated,
            after,
        )
        scanningSample(registry) { _, engine ->
            engine.update()
            engine.assertMatchesRebuild()
            val calls = gated.linkCalls
            val afterCalls = after.linkCalls

            inputs = inputs + "unrelated"
            engine.update()
            assertEquals(calls + 1, gated.linkCalls)
            assertEquals(afterCalls + 1, after.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `a gated linker follows committed failure and recovery fingerprints`() {
        val producer = FlakyReferencingProducer()
        val gated = gatedLinker(producer.descriptor.producer.id)
        scanningSample(coreRegistry(producer, gated)) { _, engine ->
            engine.update()
            engine.assertMatchesRebuild()
            val calls = gated.linkCalls

            engine.update()
            assertEquals(calls, gated.linkCalls)
            engine.assertMatchesRebuild()
            val retryCalls = gated.linkCalls

            producer.failing = false
            engine.update()
            assertEquals(retryCalls + 1, gated.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `previous format indexes relink once with gated or ungated linkers`() {
        listOf(AnsweringLinker("m-gated"), gatedLinker("referencing")).forEach { first ->
            val after = RecordingLinker("z-after")
            scanningSample(coreRegistry(ReferencingProducer("referencing"), first, after)) { _, engine ->
                engine.update()
                engine.assertMatchesRebuild()
                storePreviousFormat(engine.store.batches(), engine.store::replace)
                val calls = first.linkCalls
                val afterCalls = after.linkCalls

                engine.update()
                assertEquals(calls + 1, first.linkCalls)
                assertEquals(afterCalls + 1, after.linkCalls)
                engine.assertMatchesRebuild()
                val currentCalls = first.linkCalls
                val currentAfterCalls = after.linkCalls

                engine.update()
                assertEquals(currentCalls, first.linkCalls)
                assertEquals(currentAfterCalls, after.linkCalls)
                engine.assertMatchesRebuild()
            }
        }
    }

    @Test
    fun `removing an input unit invalidates a gated linker`() {
        val gated = gatedLinker("referencing")
        scanningSample(coreRegistry(ReferencingProducer("referencing"), gated)) { workspace, engine ->
            engine.update()
            engine.assertMatchesRebuild()
            val calls = gated.linkCalls

            workspace.delete(mainFile)
            engine.update()
            assertEquals(calls + 1, gated.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `a gated linker that reads an earlier linker runs again when that linker does`() {
        val first = object : AnsweringLinker("a-first") {
            override val inputProducers: Set<String> = setOf("referencing")
        }
        val second = object : AnsweringLinker("m-second", namespaces = emptySet()) {
            override val inputProducers: Set<String> = setOf("a-first")
        }
        val registry = coreRegistry(
            ReferencingProducer("referencing"),
            RecordingProducer("unrelated", javaSource),
            first,
            second,
        )
        scanningSample(registry) { workspace, engine ->
            workspace.write(unrelatedFile, "class Unrelated {}\n")
            engine.update()
            val calls = second.linkCalls

            workspace.write(mainFile, "found-changed\n")
            engine.update()
            assertEquals(calls + 1, second.linkCalls)

            workspace.write(unrelatedFile, "class Unrelated { int value; }\n")
            engine.update()
            assertEquals(calls + 1, second.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `a gated linker runs again when its input fails again on changed input`() {
        val producer = FlakyReferencingProducer()
        val gated = gatedLinker("flaky-referencing")
        scanningSample(coreRegistry(producer, gated)) { workspace, engine ->
            workspace.write(mainFile, "found-main\n")
            engine.update()
            engine.update()
            val calls = gated.linkCalls

            workspace.write(mainFile, "found-changed\n")
            engine.update()

            assertEquals(calls + 1, gated.linkCalls)
        }
    }

    @Test
    fun `a gated linker that names a later linker fails the scan`() {
        val gated = object : AnsweringLinker("a-first") {
            override val inputProducers: Set<String> = setOf("z-later")
        }
        val registry = coreRegistry(ReferencingProducer("referencing"), gated, RecordingLinker("z-later"))
        scanningSample(registry) { _, engine ->
            assertFailsWith<IllegalStateException> { engine.update() }
        }
    }

    private fun gatedLinker(input: String): AnsweringLinker = object : AnsweringLinker("m-gated") {
        override val inputProducers: Set<String> = setOf(input)
    }

    private fun storePreviousFormat(batches: List<FactBatch>, replace: (FactBatch) -> Unit) {
        val linkerIds = setOf("m-gated", "z-after")
        val parts = batches.filter { it.producer.id !in linkerIds }.flatMap {
            listOf(it.producer.id, it.producer.version, it.owner.kind.name, it.owner.key, it.inputFingerprint.value)
        }
        var previous = FingerprintBuilder().add("linker-base:2").addAll(parts).digestHex()
        batches.filter { it.producer.id in linkerIds }.sortedBy { it.producer.id }.forEach {
            val fingerprint = FingerprintBuilder().add(it.producer.id).add(it.producer.version).add(previous).build()
            previous = fingerprint.value
            replace(it.copy(inputFingerprint = fingerprint))
        }
    }
}
