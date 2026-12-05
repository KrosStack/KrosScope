package io.github.krosstack.kscope.analyzer.gradle.statics

import io.github.krosstack.kscope.analyzer.gradle.GradleStaticProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class StaticProviderVersionTest {
    @Test
    fun `the static provider has a new version so that stored build models are recomputed`() {
        val producer = GradleStaticProvider(CheckedInOutlines).producer

        assertEquals("kscope.build.gradle.static" to "39", producer.id to producer.version)
    }
}
