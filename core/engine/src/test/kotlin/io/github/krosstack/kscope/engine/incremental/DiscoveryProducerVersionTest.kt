package io.github.krosstack.kscope.engine.incremental

import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoveryProducerVersionTest {
    @Test
    fun `discovery invalidates inventories after distinguishing index directory case`() {
        assertEquals("2", DiscoveryUnit.producer.version)
    }
}
