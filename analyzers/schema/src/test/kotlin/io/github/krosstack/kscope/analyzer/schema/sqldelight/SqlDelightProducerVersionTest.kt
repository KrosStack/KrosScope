package io.github.krosstack.kscope.analyzer.schema.sqldelight

import kotlin.test.Test
import kotlin.test.assertEquals

class SqlDelightProducerVersionTest {
    @Test
    fun `the producer version changes with mutation reads and primary key types`() {
        assertEquals("0.1.5", SqlDelightProducer().descriptor.producer.version)
    }
}
