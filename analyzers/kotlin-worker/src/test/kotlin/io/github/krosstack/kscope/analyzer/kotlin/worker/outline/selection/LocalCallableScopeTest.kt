package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalCallableScopeTest {
    @Test
    fun `a local extension function value prevents inlining a member namesake`() {
        assertUnread("val setup: Project.() -> Unit = {}; setup(target)")
    }

    @Test
    fun `a local invoke operator makes a scalar value shadow the member helper`() {
        assertUnread("operator fun Int.invoke(project: Project) {}; val setup = 0; setup(target)")
    }

    @Test
    fun `a local function prevents inlining a member namesake`() {
        assertUnread("fun setup(project: Project) { project.plugins.apply(\"application\") }; setup(target)")
    }

    @Test
    fun `a local class constructor prevents inlining a member namesake`() {
        assertUnread("class setup(project: Project); setup(target)")
    }

    @Test
    fun `a local callable value prevents inlining a member namesake`() {
        assertUnread("val setup = { project: Project -> project.plugins.apply(\"application\") }; setup(target)")
    }

    @Test
    fun `a lambda callable parameter prevents inlining a member namesake`() {
        assertUnread("listOf({ project: Project -> project }).forEach { setup -> setup(target) }")
    }

    @Test
    fun `a destructured callable value prevents inlining a member namesake`() {
        assertUnread("val (setup, _) = Pair({ project: Project -> project }, 0); setup(target)")
    }

    @Test
    fun `a destructured receiver leaves the foreign helper unread`() {
        assertUnread(
            "val self = this; with(target) { val (self, _) = Pair(Helpers(), 0); self.setup(target) }",
            "class Helpers { fun setup(project: Project) { project.plugins.apply(\"application\") } }",
        )
    }

    private fun assertUnread(body: String, declarations: String = "") {
        val source = """
            $declarations
            class ConventionPlugin : Plugin<Project> {
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { $body }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val setup = descendants(plugin.apply).single { it.name == "setup" }

        assertEquals(false, setup.inlined)
        assertEquals(emptyList(), setup.body)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    private fun descendants(calls: List<ScriptCall>): List<ScriptCall> =
        calls.flatMap { listOf(it) + descendants(it.body) }
}
