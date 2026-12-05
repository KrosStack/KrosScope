package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalCallableApplicabilityTest {
    @Test
    fun `an inapplicable local function leaves the member helper available`() {
        assertMember("fun setup() {}; setup(target)")
    }

    @Test
    fun `an inapplicable local constructor leaves the member helper available`() {
        assertMember("class setup; setup(target)")
    }

    @Test
    fun `an inapplicable local lambda leaves the member helper available`() {
        assertMember("val setup = {}; setup(target)")
    }

    @Test
    fun `a declared noncallable local constant leaves the member helper available`() {
        assertMember("val setup: Int = 0; setup(target)")
    }

    private fun assertMember(body: String) {
        val source = """
            class ConventionPlugin : Plugin<Project> {
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { $body }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val setup = plugin.apply.single { it.name == "setup" }

        assertEquals(true, setup.inlined)
        assertEquals(listOf("java"), setup.body.single { it.name == "apply" }.literals())
        assertEquals(emptyList(), plugin.notInlined)
    }
}
