package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.Test
import kotlin.test.assertEquals

class PluginEntryFallbackTest {
    @Test
    fun `a Project typealias retains its plugin class and apply body as on main`() {
        val source = """
            package acme
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            typealias BuildProject = Project
            class ConventionPlugin : Plugin<BuildProject> {
                override fun apply(project: BuildProject) { project.plugins.apply("java") }
            }
        """.trimIndent()
        val plugins = outline(source)

        assertEquals(listOf("acme.ConventionPlugin"), plugins.map { it.name })
        val calls = plugins.single().apply
        assertEquals(listOf("val", "apply"), calls.map { it.name })
        assertEquals(listOf("BuildProject"), calls.first().typeArguments)
        assertEquals("project", calls.first().arguments.single().literal)
        assertEquals("project.plugins", calls.last().receiver)
        assertEquals("java", calls.last().arguments.single().literal)
        assertEquals(emptyList(), plugins.single().notInlined)
    }

    @Test
    fun `a vararg override cannot replace the Plugin entry point`() {
        val source = """
            package acme
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            interface ManyProjects { fun apply(vararg projects: Project) }
            class ConventionPlugin : ManyProjects, Plugin<Project> {
                override fun apply(vararg projects: Project) { plugins.apply("application") }
                override fun apply(project: Project) { project.plugins.apply("java") }
            }
        """.trimIndent()
        val plugins = outline(source)

        assertEquals(listOf("acme.ConventionPlugin"), plugins.map { it.name })
        val calls = plugins.single().apply
        assertEquals(listOf("val", "apply"), calls.map { it.name })
        assertEquals(listOf("Project"), calls.first().typeArguments)
        assertEquals("project", calls.first().arguments.single().literal)
        assertEquals("project.plugins", calls.last().receiver)
        assertEquals("java", calls.last().arguments.single().literal)
        assertEquals(listOf("apply"), plugins.single().notInlined)
    }

    private fun outline(source: String): List<PluginClassOutline> = OutlineFixture().use {
        it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses
    }
}
