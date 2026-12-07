package io.github.krosstack.kscope.engine.pipeline.synthesis

import io.github.krosstack.kscope.engine.RecordingLinker
import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.scanningSample
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.OwnershipKind
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SynthesisRecoveryTest {
    @Test
    fun `a current owner fails after cache loss and recovers without changing its inputs`() {
        val synthesis = IncompleteSynthesizer()
        scanningSample(coreRegistry(synthesis)) { workspace, engine ->
            engine.update()
            val before = engine.synthesisBatches()
            Files.delete(workspace.indexDirectory.resolve("synthetic-sources.json"))
            synthesis.failing = true
            val failed = engine.update()
            val owner = failed.failedUnits.single().owner
            assertEquals(
                before.single { it.owner == owner }.facts,
                engine.store.batch(
                    synthesis.descriptor.producer,
                    owner,
                )?.facts?.filterNot { it.isError() },
            )
            assertEquals(before.filter { it.owner != owner }, engine.synthesisBatches().filter { it.owner != owner })
            synthesis.failing = false
            assertTrue(engine.update().failedUnits.isEmpty())
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `stale owner keeps good sources and facts through repeated failures and relinks on recovery`() {
        assertTrue(checkRepeatedFailures(RecordingLinker("linker")))
    }

    @Test
    fun `a gated linker sees failed inputs repeated failures and recovery`() {
        assertTrue(checkRepeatedFailures(RecordingLinker("linker", setOf("test.incomplete"))))
    }

    private fun checkRepeatedFailures(linker: RecordingLinker): Boolean {
        val synthesis = IncompleteSynthesizer()
        val consumer = RecordingProducer("consumer", granularity = OwnershipKind.SOURCE_SET)
        return scanningSample(coreRegistry(synthesis, consumer, linker)) { workspace, engine ->
            engine.update()
            val before = engine.synthesisBatches()
            val sources = consumer.syntheticSources
            synthesis.failing = true
            workspace.write("app/build.gradle.kts", "plugins { id(\"changed\") }\n")
            val failed = engine.update()
            assertEquals(1, failed.failedUnits.size)
            assertEquals(sources, consumer.syntheticSources)
            assertEquals(failed.failedUnits, engine.update().failedUnits)
            assertEquals(2, linker.linkCalls)
            val owner = failed.failedUnits.single().owner
            assertEquals(
                before.single { it.owner == owner }.facts,
                engine.synthesisBatches().single { it.owner == owner }.facts.filterNot { it.isError() },
            )
            synthesis.failure = "another unreadable input"
            workspace.write("app/build.gradle.kts", "plugins { id(\"changed-again\") }\n")
            assertEquals(failed.failedUnits, engine.update().failedUnits)
            assertEquals(
                listOf(synthesis.failure),
                engine.synthesisBatches().flatMap { it.facts }
                    .filterIsInstance<Fact.OfDiagnostic>().filter { it.isError() }.map { it.value.message },
            )
            assertEquals(before.filter { it.owner != owner }, engine.synthesisBatches().filter { it.owner != owner })
            assertEquals(3, linker.linkCalls)
            synthesis.failing = false
            assertTrue(engine.update().failedUnits.isEmpty())
            assertEquals(4, linker.linkCalls)
            engine.update(verify = true).verify?.matches == true
        }
    }

    @Test
    fun `the first failed scan stores only errors and retries without changed bytes`() {
        val synthesis = IncompleteSynthesizer().apply { failing = true }
        scanningSample(coreRegistry(synthesis)) { _, engine ->
            val failed = engine.update()
            val owner = failed.failedUnits.single().owner
            assertTrue(engine.synthesisBatches().single { it.owner == owner }.facts.all { it.isError() })
            synthesis.failing = false
            assertTrue(engine.update().failedUnits.isEmpty())
            engine.assertMatchesRebuild()
        }
    }

    private fun ScanEngine.synthesisBatches() = store.batches().filter { it.producer.id == "test.incomplete" }

    private fun Fact.isError() = this is Fact.OfDiagnostic && value.severity == DiagnosticSeverity.ERROR
}
