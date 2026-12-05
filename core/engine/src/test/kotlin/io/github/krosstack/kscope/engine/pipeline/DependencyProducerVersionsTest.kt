package io.github.krosstack.kscope.engine.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals

class DependencyProducerVersionsTest {
    @Test
    fun `dependency conversions invalidate output after rejecting symlink tree roots`() {
        val versions = listOf(CoordinateStage.producer, JvmLibraryStage.producer).associate { it.id to it.version }

        assertEquals(mapOf("kscope.engine.coordinates" to "2", "kscope.engine.jvm-libraries" to "4"), versions)
    }
}
