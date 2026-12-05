package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.Test
import kotlin.test.assertEquals

class PluginTargetEntryTest {
    @Test
    fun `a Settings plugin retains its entry point before an unrelated Project override`() {
        val source = """
            package acme
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            import org.gradle.api.initialization.Settings
            interface ProjectAction { fun apply(project: Project) }
            class ConventionPlugin : Plugin<Settings>, ProjectAction {
                override fun apply(settings: Settings) { settings.plugins.apply("settings-plugin") }
                override fun apply(project: Project) { project.plugins.apply("java") }
            }
        """.trimIndent()
        val plugin = outline(source)

        assertEquals("acme.ConventionPlugin", plugin.name)
        assertEquals(listOf("val", "apply"), plugin.apply.map { it.name })
        assertEquals(listOf("Settings"), plugin.apply.first().typeArguments)
        assertEquals("settings", plugin.apply.first().arguments.single().literal)
        assertEquals("settings.plugins", plugin.apply.last().receiver)
        assertEquals("settings-plugin", plugin.apply.last().arguments.single().literal)
        assertEquals(listOf("apply"), plugin.notInlined)
    }

    private fun outline(source: String): PluginClassOutline = OutlineFixture().use {
        it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
    }
}
