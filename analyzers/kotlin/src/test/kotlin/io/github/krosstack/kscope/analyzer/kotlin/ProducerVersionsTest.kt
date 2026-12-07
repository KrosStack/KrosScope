package io.github.krosstack.kscope.analyzer.kotlin

import io.github.krosstack.kscope.analyzer.kotlin.linking.ExpectActualConventionLinker
import io.github.krosstack.kscope.analyzer.kotlin.linking.QualifiedNameLinker
import io.github.krosstack.kscope.analyzer.kotlin.linking.TestSubjectLinker
import io.github.krosstack.kscope.analyzer.kotlin.linking.VariantAlternativeLinker
import kotlin.test.Test
import kotlin.test.assertEquals

class ProducerVersionsTest {
    @Test
    fun `declaration producers invalidate stored output after parameter defaults are recorded`() {
        val versions = listOf(
            KotlinAnalyzerProducer().descriptor,
            KotlinSyntaxProducer().descriptor,
            QualifiedNameLinker().descriptor,
            TestSubjectLinker().descriptor,
            ExpectActualConventionLinker().descriptor,
            VariantAlternativeLinker().descriptor,
        )
            .associate { it.producer.id to it.producer.version }

        assertEquals(
            mapOf(
                "kscope.analyzer.kotlin" to "0.1.8",
                "kscope.analyzer.kotlin.syntax" to "0.1.5",
                "kscope.kotlin.qualified-name-linker" to "0.1.2",
                "kscope.kotlin.test-subject-linker" to "0.1.4",
                "kscope.kotlin.expect-actual-linker" to "0.1.1",
                "kscope.kotlin.variant-alternative-linker" to "0.1.1",
            ),
            versions,
        )
    }

    @Test
    fun `syntax declarations invalidate stored output after parameter defaults are recorded`() {
        val producer = KotlinSyntaxProducer().descriptor.producer

        assertEquals("kscope.analyzer.kotlin.syntax" to "0.1.5", producer.id to producer.version)
    }
}
