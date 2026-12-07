package io.github.krosstack.kscope.analyzer.history

import io.github.krosstack.kscope.model.DiagnosticSeverity
import java.nio.file.Path
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryRetryProbeTest {
    @Test
    fun `an incomplete git command emits only an error so unchanged history can be retried`() {
        val producer = GitHistoryProducer(GitProcess("git-unavailable-for-history-probe", Duration.ofSeconds(1)))

        val emitted = produceHistory(listOf("Core.kt"), Path.of("."), "captured", producer)

        assertEquals(1, emitted.facts.size)
        val diagnostic = emitted.diagnostics.single()
        assertEquals("history.not-available", diagnostic.code.value)
        assertEquals(DiagnosticSeverity.ERROR, diagnostic.severity)
    }

    @Test
    fun `a failed git log emits only a retryable error`() {
        SyntheticRepository().use { repository ->
            val emitted = produceHistory(listOf("Core.kt"), repository.directory, "unavailable-revision")

            assertEquals(1, emitted.facts.size)
            assertEquals("history.not-available", emitted.diagnostics.single().code.value)
            assertEquals(DiagnosticSeverity.ERROR, emitted.diagnostics.single().severity)
        }
    }
}
