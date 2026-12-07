package io.github.krosstack.kscope.analyzer.android.reading

import io.github.krosstack.kscope.analyzer.android.ResourceProducer
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.analyzer.android.facts
import io.github.krosstack.kscope.analyzer.android.manifest.ManifestProducer
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.spi.FactProducer
import kotlin.test.Test
import kotlin.test.assertEquals

class ProducerReadFailureProbeTest {
    @Test
    fun `resource read failures emit only errors and recover with the same input`() {
        checkRecovery(ResourceProducer(), "app/src/main/res/values/strings.xml", "android.resource.unreadable")
    }

    @Test
    fun `manifest read failures emit only errors and recover with the same input`() {
        checkRecovery(ManifestProducer(), "app/src/main/AndroidManifest.xml", "android.manifest.unreadable")
    }

    private fun checkRecovery(producer: FactProducer, path: String, code: String) {
        val tree = SampleTree("ui")
        val artifact = tree.artifact(path)
        val files = UnreadableFiles(tree.files, path)
        val request = tree.requestFor(listOf(tree.unitOf(artifact))).copy(files = files)
        val failed = mutableListOf<FactBatch>()
        producer.produce(request) { failed += it }
        val severities = failed.facts().filterIsInstance<Fact.OfDiagnostic>().map {
            it.value.severity
        }
        assertEquals(listOf(DiagnosticSeverity.ERROR), severities)
        assertEquals(listOf(code), failed.facts().map { (it as Fact.OfDiagnostic).value.code.value })
        files.restore()
        val recovered = mutableListOf<FactBatch>()
        producer.produce(request) { recovered += it }
        assertEquals(tree.produce(producer) { it.ref.path.value == path }, recovered)
    }
}
