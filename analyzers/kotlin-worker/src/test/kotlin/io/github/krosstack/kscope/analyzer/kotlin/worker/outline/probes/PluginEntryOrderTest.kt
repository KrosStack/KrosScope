package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class PluginEntryOrderTest {
    @Test
    fun `a qualified first apply retains main's outline before a vararg overload`() {
        val source = """
            package acme
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            interface ManyProjects { fun apply(vararg projects: Project) }
            class ConventionPlugin : Plugin<Project>, ManyProjects {
                override fun apply(project: org.gradle.api.Project) { project.plugins.apply("java") }
                override fun apply(vararg projects: Project) { projects.first().plugins.apply("application") }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        assertEquals("acme.ConventionPlugin", plugin.name)
        assertEquals(listOf("org.gradle.api.Project"), plugin.apply.first().typeArguments)
        assertEquals(listOf("val", "apply"), plugin.apply.map { it.name })
        assertEquals("project", plugin.apply.first().arguments.single().literal)
        assertEquals("project.plugins", plugin.apply.last().receiver)
        assertEquals("java", plugin.apply.last().arguments.single().literal)
        assertEquals(listOf("apply"), plugin.notInlined)
    }
}
