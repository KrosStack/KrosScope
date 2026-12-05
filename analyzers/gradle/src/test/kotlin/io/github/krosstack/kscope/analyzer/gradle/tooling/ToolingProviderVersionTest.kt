package io.github.krosstack.kscope.analyzer.gradle.tooling

import io.github.krosstack.kscope.analyzer.gradle.GradleToolingProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class ToolingProviderVersionTest {
    @Test
    fun `the tooling provider has a new version so that stored build models are recomputed`() {
        val producer = GradleToolingProvider(java.nio.file.Files.createTempDirectory("kscope-version")).producer

        assertEquals("kscope.build.gradle.tooling" to "7", producer.id to producer.version)
    }
}
