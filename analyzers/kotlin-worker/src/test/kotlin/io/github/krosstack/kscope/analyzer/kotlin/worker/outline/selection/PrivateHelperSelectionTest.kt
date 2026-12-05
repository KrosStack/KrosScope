package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class PrivateHelperSelectionTest {
    @Test
    fun `a type check on a shadowing parameter cannot establish a private helper above an opaque base`() {
        assertHelper(
            "private fun setup(project: Project) { project.plugins.apply(\"java\") }",
            "fun inspect(target: Any) { if (target is Project) { println(target) } }; setup(target)",
            inlined = false,
        )
    }

    @Test
    fun `an opaque base declines a private helper on the plugin`() {
        assertHelper("private fun setup(project: Project) { project.plugins.apply(\"java\") }", inlined = false)
    }

    @Test
    fun `an opaque base declines a private helper through this`() {
        assertHelper(
            "private fun setup(project: Project) { project.plugins.apply(\"java\") }",
            "this.setup(target)",
            inlined = false,
        )
    }

    @Test
    fun `an opaque base declines a private helper through an alias`() {
        assertHelper(
            "private fun setup(project: Project) { project.plugins.apply(\"java\") }",
            "val self = this; self.setup(target)",
            inlined = false,
        )
    }

    @Test
    fun `an opaque base declines named arguments of a private helper`() {
        assertHelper(
            "private fun setup(project: Project) { project.plugins.apply(\"java\") }",
            "setup(project = target)",
            inlined = false,
        )
    }

    @Test
    fun `an opaque ancestor declines the entry to a private helper chain`() {
        val source = """
            class ConventionPlugin : external.Base(), Plugin<Project> {
                private fun configure(project: Project) { setup(project) }
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { configure(target) }
            }
        """.trimIndent()

        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        val configure = plugin.apply.single { it.name == "configure" }
        assertEquals(false, configure.inlined)
        assertEquals(emptyList(), configure.body)
        assertEquals(listOf("configure"), plugin.notInlined)
    }
}
