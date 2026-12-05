package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.libraries.LibraryTargetProducer
import io.github.krosstack.kscope.analyzer.jni.loads.LoadCallProducer
import io.github.krosstack.kscope.spi.ProducerDescriptor
import kotlin.test.Test
import kotlin.test.assertEquals

class ProducerVersionsTest {
    @Test
    fun `every producer whose output changed has a new version so that stored facts are recomputed`() {
        val versions = listOf(
            JniLinker().descriptor,
            NativeFunctionProducer().descriptor,
            LibraryTargetProducer().descriptor,
            LoadCallProducer().descriptor,
        ).associate { it.id() to it.producer.version }
        val expected = mapOf(
            "kscope.jni.linker" to "0.2.9",
            "kscope.jni.native-functions" to "0.2.2",
            "kscope.jni.library-targets" to "0.1.4",
            "kscope.jni.load-calls" to "0.2.3",
        )
        assertEquals(expected, versions)
    }

    private fun ProducerDescriptor.id() = producer.id
}
