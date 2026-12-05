package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiverSelectionTest {
    @Test
    fun `a lambda parameter cannot impersonate an alias of the plugin`() {
        assertReceiver("val self = this; listOf(target).forEach { self -> self.setup(target) }", false)
    }

    @Test
    fun `a mutable alias cannot prove the identity of a qualified receiver`() {
        assertReceiver("var self = this; self.setup(target)", false)
    }

    @Test
    fun `a unique helper on this is accepted inside an unwrapped lambda`() {
        assertReceiver("with(target) { this.setup(target) }", true)
    }

    @Test
    fun `a labelled plugin receiver remains available inside a lambda`() {
        assertReceiver("with(target) { this@ConventionPlugin.setup(target) }", true)
    }

    @Test
    fun `a stable alias of the plugin remains available inside a target lambda`() {
        assertReceiver("val self = this; with(target) { self.setup(target) }", true)
    }

    @Test
    fun `a non inner plugin retains access to its outer companion helper`() {
        val source = """
            package acme
            class Holder {
                companion object {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            }
        """.trimIndent()

        assertOutline(source, true)
    }

    @Test
    fun `a source helper on another constructed instance has an unread outcome`() {
        val source = """
            package acme
            class Helpers { fun setup(project: Project) { project.plugins.apply("application") } }
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { val helper = Helpers(); helper.setup(target) }
            }
        """.trimIndent()

        assertOutline(source, false)
    }

    @Test
    fun `a source helper reached through a constructor property has an unread outcome`() {
        val source = """
            package acme
            class Helpers { fun setup(project: Project) { project.plugins.apply("application") } }
            class Holder(val helper: Helpers)
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { val holder = Holder(Helpers()); holder.helper.setup(target) }
            }
        """.trimIndent()

        assertOutline(source, false)
    }

    private fun assertReceiver(body: String, inlined: Boolean) {
        val source = """
            package acme
            class ConventionPlugin : Plugin<Project> {
                fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { $body }
            }
        """.trimIndent()

        assertOutline(source, inlined)
    }

    private fun assertOutline(source: String, inlined: Boolean) {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val calls = descendants(plugin.apply)
        val helper = calls.single { it.name == "setup" }

        assertEquals(inlined, helper.inlined)
        assertEquals(if (inlined) listOf("val", "apply") else emptyList(), helper.body.map { it.name })
        assertEquals(
            if (inlined) listOf("java") else emptyList(),
            calls.filter { it.name == "apply" }
                .flatMap { it.literals() },
        )
        assertEquals(if (inlined) emptyList() else listOf("setup"), plugin.notInlined)
    }

    private fun descendants(calls: List<ScriptCall>): List<ScriptCall> =
        calls.flatMap { listOf(it) + descendants(it.body) }
}
