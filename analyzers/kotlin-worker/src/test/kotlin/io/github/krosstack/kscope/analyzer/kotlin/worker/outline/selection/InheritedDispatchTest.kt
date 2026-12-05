package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class InheritedDispatchTest {
    @Test
    fun `an inherited body leaves a virtual override pair unread`() {
        val source = """
            package acme
            open class Base {
                fun configure(project: Project) { setup(project) }
                open fun setup(project: Project) { project.plugins.apply("application") }
            }
            class ConventionPlugin : Base(), Plugin<Project> {
                override fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { configure(target) }
            }
        """.trimIndent()

        assertApplications(source, emptyList(), listOf("configure"), unread = listOf("setup"))
    }

    @Test
    fun `an inherited interface body leaves an override pair unread`() {
        val source = """
            package acme
            interface Base {
                fun configure(project: Project) { setup(project) }
                fun setup(project: Project) { project.plugins.apply("application") }
            }
            class ConventionPlugin : Base, Plugin<Project> {
                override fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { configure(target) }
            }
        """.trimIndent()

        assertApplications(source, emptyList(), listOf("configure"), unread = listOf("setup"))
    }

    @Test
    fun `a companion helper and an outer object helper compete`() {
        val source = """
            package acme
            object Holder {
                fun setup(project: Project) { project.plugins.apply("application") }
                class ConventionPlugin : Plugin<Project> {
                    companion object {
                        fun setup(project: Project) { project.plugins.apply("java") }
                    }
                    override fun apply(target: Project) { setup(target) }
                }
            }
        """.trimIndent()

        assertApplications(source, emptyList(), emptyList(), unread = listOf("setup"))
    }

    @Test
    fun `a source superclass import alias keeps its declaration identity`() {
        val plugin = """
            package acme
            import actual.Base as Parent
            class ConventionPlugin : Parent(), Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        val base = """
            package actual
            open class Base { fun setup(project: Project) { project.plugins.apply("java") } }
        """.trimIndent()

        assertApplications(plugin, listOf("java"), listOf("setup"), base)
    }

    private fun assertApplications(
        source: String,
        ids: List<String>,
        inlined: List<String>,
        base: String = "",
        unread: List<String> = emptyList(),
    ) {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source, "Base.kt" to base)
                .getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val calls = descendants(plugin.apply)

        assertEquals(ids, calls.filter { it.name == "apply" }.flatMap { it.literals() })
        assertEquals(inlined, calls.filter { it.inlined }.map { it.name })
        assertEquals(List(inlined.size) { "val" }, calls.filter { it.inlined }.map { it.body.first().name })
        assertEquals(unread, plugin.notInlined)
    }

    private fun descendants(calls: List<ScriptCall>): List<ScriptCall> =
        calls.flatMap { listOf(it) + descendants(it.body) }
}
