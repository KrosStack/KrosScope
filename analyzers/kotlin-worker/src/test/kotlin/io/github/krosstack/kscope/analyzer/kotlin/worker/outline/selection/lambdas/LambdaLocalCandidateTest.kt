package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.lambdas

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertLambdaName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class LambdaLocalCandidateTest {
    @Test
    fun `an untyped lambda parameter counts without inferring its type`() {
        assertLambdaName("external { setup -> setup(target) }", selected = false)
    }

    @Test
    fun `an implicit parameter counts when called without inferring its type`() {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts(
                "ConventionPlugin.kt" to """
                    fun it(project: Project) { project.plugins.apply("java") }
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { external { it(target) } }
                    }
                """.trimIndent(),
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val call = plugin.apply.single { it.name == "external" }.body.single { it.name == "it" }
        assertEquals("it", call.name)
        assertFalse(call.inlined)
        assertEquals(emptyList(), call.body)
        assertEquals(listOf("it"), plugin.notInlined)
    }
}
