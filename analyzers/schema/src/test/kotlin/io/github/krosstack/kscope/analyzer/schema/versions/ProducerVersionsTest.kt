package io.github.krosstack.kscope.analyzer.schema.versions

import io.github.krosstack.kscope.analyzer.schema.generator.GeneratorInputSynthesizer
import io.github.krosstack.kscope.analyzer.schema.openapi.OpenApiProducer
import io.github.krosstack.kscope.analyzer.schema.proto.WireKotlinSynthesizer
import io.github.krosstack.kscope.analyzer.schema.room.RoomLinker
import io.github.krosstack.kscope.analyzer.schema.sqldelight.SqlDelightLinker
import io.github.krosstack.kscope.analyzer.schema.sqldelight.SqlDelightProducer
import io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis.SqlDelightSynthesizer
import io.github.krosstack.kscope.analyzer.schema.web.WebBundleProducer
import io.github.krosstack.kscope.spi.ProducerDescriptor
import kotlin.test.Test
import kotlin.test.assertEquals

class ProducerVersionsTest {
    @Test
    fun `every producer whose output changed has a new version so that stored facts are recomputed`() {
        val versions = listOf(
            OpenApiProducer().descriptor,
            RoomLinker().descriptor,
            GeneratorInputSynthesizer().descriptor,
            WireKotlinSynthesizer().descriptor,
            SqlDelightProducer().descriptor,
            SqlDelightSynthesizer().descriptor,
            WebBundleProducer().descriptor,
            WireKotlinSynthesizer().descriptor,
            SqlDelightLinker().descriptor,
        ).associate { it.id() to it.producer.version }
        val expected = mapOf(
            "kscope.schema.openapi" to "0.1.1",
            "kscope.schema.room-linker" to "0.1.6",
            "kscope.schema.generator-inputs" to "0.1.4",
            "kscope.schema.sqldelight" to "0.1.5",
            "kscope.schema.sqldelight-stubs" to "0.1.12",
            "kscope.web.bundles" to "0.1.6",
            "kscope.schema.wire-kotlin" to "0.1.4",
            "kscope.schema.sqldelight-linker" to "0.1.1",
        )
        assertEquals(expected, versions)
    }

    private fun ProducerDescriptor.id() = producer.id
}
