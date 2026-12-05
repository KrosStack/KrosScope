package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.UpdateReport
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.spi.graph.GraphStore
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal object SynthesisRecoveryAssertions {
    fun reported(report: UpdateReport, unreadablePath: String) {
        assertTrue(
            report.diagnostics.any {
                it.severity == DiagnosticSeverity.ERROR && unreadablePath in it.message
            },
        )
    }

    fun retained(engine: ScanEngine, before: List<FactBatch>, unreadablePath: String) {
        val producer = before.first().producer
        val store = engine.graph() as GraphStore
        val after = store.batches().filter { it.producer == producer }
        val errors = after.flatMap { it.facts }.filterIsInstance<Fact.OfDiagnostic>()
            .filter { it.value.severity == DiagnosticSeverity.ERROR }
        assertTrue(errors.any { unreadablePath in it.value.message })
        assertEquals(
            before.map { it.facts },
            after.map { batch ->
                batch.facts.filterNot { it is Fact.OfDiagnostic && it.value.severity == DiagnosticSeverity.ERROR }
            },
        )
    }

    fun incompleteCache(config: WorkspaceConfig) {
        val cache = KscopeJson.parseToJsonElement(
            Files.readString(config.indexDirectory.resolve("synthetic-sources.json")),
        ).jsonObject.values.single().jsonObject
        assertEquals(JsonNull, cache["fingerprint"])
    }
}
