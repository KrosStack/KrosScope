package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerIdentity
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.declare.SyntaxFactPass
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import kotlin.test.Test
import kotlin.test.assertEquals

class HeaderTokensProbeTest {
    @Test
    fun `an omitted comment still separates header tokens`() {
        TemporarySources().use { sources ->
            val module = sources.module("Subject.kt" to "fun/**/label() {}")
            val batches = ScriptParser().use {
                SyntaxFactPass(WorkerIdentity.producer, it).batchSequence(listOf(module)).toList()
            }

            assertEquals("fun label()", batches.symbols().single { it.name == "label" }.signature)
        }
    }
}
