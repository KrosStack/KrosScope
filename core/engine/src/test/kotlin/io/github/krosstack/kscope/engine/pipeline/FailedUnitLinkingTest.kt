package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.AnsweringLinker
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.descriptorOf
import io.github.krosstack.kscope.engine.kotlinSource
import io.github.krosstack.kscope.engine.scanningSample
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.BoundaryLinker
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.graph.GraphReader
import kotlin.test.Test
import kotlin.test.assertEquals

class FailedUnitLinkingTest {
    private val mainFile = "app/src/main/kotlin/com/example/app/Main.kt"

    @Test
    fun `linkers run again when a unit that failed is produced successfully`() {
        val producer = FlakyReferencingProducer()
        val linker = AnsweringLinker("linker")
        scanningSample(coreRegistry(producer, linker)) { workspace, engine ->
            workspace.write(mainFile, "found-main\n")
            engine.update()
            assertEquals(1, linker.linkCalls)

            producer.failing = false
            engine.update()

            assertEquals(2, linker.linkCalls)
            engine.assertMatchesRebuild()
        }
    }

    @Test
    fun `linkers stay current while a unit keeps failing and after it recovered`() {
        val producer = FlakyReferencingProducer()
        val linker = AnsweringLinker("linker")
        scanningSample(coreRegistry(producer, linker)) { workspace, engine ->
            workspace.write(mainFile, "found-main\n")
            engine.update()
            engine.update()
            assertEquals(1, linker.linkCalls)

            producer.failing = false
            engine.update()
            engine.update()
            assertEquals(2, linker.linkCalls)
        }
    }

    @Test
    fun `a linker stored under a base of an older build is run once and then stays current`() {
        val linker = AnsweringLinker("linker")
        scanningSample(coreRegistry(FlakyReferencingProducer(), linker)) { workspace, engine ->
            workspace.write(mainFile, "found-main\n")
            engine.update()
            val stored = engine.store.batches().single { it.producer.id == "linker" }
            engine.store.replace(FactBatch(stored.producer, stored.owner, Fingerprint("older-base"), stored.facts))
            assertEquals(1, linker.linkCalls)

            engine.update()
            assertEquals(2, linker.linkCalls)

            engine.update()
            assertEquals(2, linker.linkCalls)
        }
    }

    @Test
    fun `a declared downstream linker stays current through unchanged errors and follows recovery`() {
        checkLinkerRecovery(setOf("a-first"))
    }

    @Test
    fun `an ungated downstream linker stays current through unchanged errors and follows recovery`() {
        checkLinkerRecovery(emptySet())
    }

    private fun checkLinkerRecovery(inputs: Set<String>) {
        val first = FailingDiagnosticLinker()
        val second = ObservingDiagnosticLinker(inputs)
        scanningSample(coreRegistry(first, second)) { workspace, engine ->
            engine.update()
            assertEquals("fake.failed", second.observed)
            engine.assertMatchesRebuild()
            val failedCalls = first.calls to second.calls

            engine.update()
            assertEquals(failedCalls, first.calls to second.calls)
            engine.assertMatchesRebuild()

            first.failing = false
            workspace.write(mainFile, "found-recovered\n")
            val beforeRecovery = first.calls to second.calls
            engine.update()
            assertEquals(beforeRecovery.first + 1, first.calls)
            assertEquals(beforeRecovery.second + 1, second.calls)
            assertEquals("fake.recovered", second.observed)
            engine.assertMatchesRebuild()
            val recoveredCalls = first.calls to second.calls

            engine.update()
            assertEquals(recoveredCalls, first.calls to second.calls)
            engine.assertMatchesRebuild()
        }
    }
}

private class FailingDiagnosticLinker : BoundaryLinker {
    override val descriptor = descriptorOf("a-first", kotlinSource, OwnershipKind.WORKSPACE)
    var failing = true
    var calls = 0
        private set

    override fun link(graph: GraphReader, sink: FactSink) {
        calls++
        val severity = if (failing) DiagnosticSeverity.ERROR else DiagnosticSeverity.INFO
        val code = if (failing) "fake.failed" else "fake.recovered"
        val diagnostic = Diagnostic(severity, ReasonCode(code), code, null)
        val owner = OwnershipUnit(OwnershipKind.WORKSPACE, "ignored")
        sink.accept(
            FactBatch(descriptor.producer, owner, Fingerprint("ignored"), listOf(Fact.OfDiagnostic(diagnostic))),
        )
    }
}

private class ObservingDiagnosticLinker(override val inputProducers: Set<String>) : BoundaryLinker {
    override val descriptor = descriptorOf("z-second", kotlinSource, OwnershipKind.WORKSPACE)
    var calls = 0
        private set
    var observed = ""
        private set

    override fun link(graph: GraphReader, sink: FactSink) {
        calls++
        observed = graph.diagnostics().single { it.code.value in setOf("fake.failed", "fake.recovered") }.code.value
        val diagnostic = Diagnostic(DiagnosticSeverity.INFO, ReasonCode("fake.observed"), observed, null)
        val owner = OwnershipUnit(OwnershipKind.WORKSPACE, "ignored")
        sink.accept(
            FactBatch(descriptor.producer, owner, Fingerprint("ignored"), listOf(Fact.OfDiagnostic(diagnostic))),
        )
    }
}
