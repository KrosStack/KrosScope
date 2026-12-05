package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import kotlin.test.Test
import kotlin.test.assertEquals

class SqlDelightSynthesizerVersionTest {
    @Test
    fun `the synthesizer version changes with source completeness function certainty and cast types`() {
        assertEquals("0.1.12", SqlDelightSynthesizer().descriptor.producer.version)
    }
}
