package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class BuildDslCallTest {
    @Test
    fun `qualified calls of functions imported from outside the sources are not helper calls`() {
        val plugin = pluginOf(
            """
                import org.gradle.kotlin.dsl.apply
                import org.gradle.kotlin.dsl.configure
                import org.gradle.kotlin.dsl.dependencies
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) {
                        target.pluginManager.apply("acme.lint")
                        target.extensions.configure<LibraryExtension> { resourcePrefix = "lib_" }
                        target.dependencies { add("implementation", "g:a:1") }
                    }
                }
            """.trimIndent(),
        )

        assertEquals(emptyList(), plugin.notInlined)
        assertEquals(listOf("apply", "configure", "dependencies", "add"), calls(plugin).map { it.name }.drop(1))
    }

    @Test
    fun `a positional apply on the plugin manager is not the entry point of a plugin class`() {
        val plugin = pluginOf(
            """
                class Other : Plugin<Project> { override fun apply(target: Project) {} }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) {
                        with(target) { with(pluginManager) { apply("com.android.library") } }
                    }
                }
            """.trimIndent(),
        )
        val apply = calls(plugin).single { it.name == "apply" }

        assertEquals(emptyList(), plugin.notInlined)
        assertEquals(listOf(false, "com.android.library"), listOf(apply.inlined) + apply.literals())
    }

    @Test
    fun `a call a source helper cannot be followed for stays an ordinary call`() {
        val plugin = pluginOf(
            """
                class Elsewhere { fun apply(id: String) {} }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { with(target.pluginManager) { apply("acme.lint") } }
                }
            """.trimIndent(),
        )
        val apply = calls(plugin).single { it.name == "apply" }

        assertEquals(listOf("apply"), plugin.notInlined)
        assertEquals(listOf(false, "acme.lint"), listOf(apply.inlined) + apply.literals())
    }

    private fun pluginOf(source: String): PluginClassOutline = OutlineFixture().use {
        it.ofSourceTexts(mapOf("ConventionPlugin.kt" to source)).getValue("ConventionPlugin.kt")
            .pluginClasses.single { plugin -> plugin.name.endsWith("ConventionPlugin") }
    }

    private fun calls(plugin: PluginClassOutline): List<ScriptCall> = descendants(plugin.apply)

    private fun descendants(calls: List<ScriptCall>): List<ScriptCall> =
        calls.flatMap { listOf(it) + descendants(it.body) }
}
