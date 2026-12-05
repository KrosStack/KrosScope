package io.github.krosstack.kscope.analyzer.android

import io.github.krosstack.kscope.analyzer.android.aidl.linking.AidlLinker
import io.github.krosstack.kscope.analyzer.android.aidl.stub.AidlSurfaceSynthesizer
import io.github.krosstack.kscope.analyzer.android.linking.JvmClassLinker
import io.github.krosstack.kscope.analyzer.android.linking.ResourceLinker
import io.github.krosstack.kscope.analyzer.android.manifest.ManifestProducer
import io.github.krosstack.kscope.analyzer.android.rclass.RClassSynthesizer
import io.github.krosstack.kscope.analyzer.android.viewbinding.ViewBindingSynthesizer
import io.github.krosstack.kscope.spi.ProducerDescriptor
import kotlin.test.Test
import kotlin.test.assertEquals

class ProducerVersionsTest {
    @Test
    fun `every producer whose output changed has a new version so that stored facts are recomputed`() {
        val versions = listOf(
            ManifestProducer().descriptor,
            ResourceProducer().descriptor,
            RClassSynthesizer().descriptor,
            ViewBindingSynthesizer().descriptor,
            AidlLinker().descriptor,
            AidlSurfaceSynthesizer().descriptor,
            JvmClassLinker().descriptor,
            ResourceLinker().descriptor,
        ).associate { it.id() to it.producer.version }
        val expected = mapOf(
            "kscope.android.manifest" to "0.1.3",
            "kscope.android.resources" to "0.2.4",
            "kscope.android.r-class" to "0.1.6",
            "kscope.android.view-binding" to "0.1.6",
            "kscope.android.aidl-linker" to "0.1.9",
            "kscope.android.aidl-surface" to "0.1.1",
            "kscope.android.jvm-class-linker" to "0.1.9",
            "kscope.android.resource-linker" to "0.1.9",
        )
        assertEquals(expected, versions)
    }

    private fun ProducerDescriptor.id() = producer.id
}
