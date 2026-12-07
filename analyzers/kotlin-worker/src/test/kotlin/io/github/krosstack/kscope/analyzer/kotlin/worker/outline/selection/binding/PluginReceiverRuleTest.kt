package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class PluginReceiverRuleTest {
    @Test
    fun `a lambda label sharing the plugin class name cannot establish plugin this`() {
        assertBindingSelection(
            """
                class Foreign { fun setup(project: Project) { project.plugins.apply("application") } }
                fun ConventionPlugin(action: Foreign.() -> Unit) {}
                class ConventionPlugin : Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { ConventionPlugin { this@ConventionPlugin.setup(target) } }
                }
            """.trimIndent(),
            selected = false,
            unread = listOf("ConventionPlugin"),
        )
    }

    @Test
    fun `parentheses permit binding to distinguish public namesakes`() {
        assertReceiverRule("with((this)) { setup(target) }", selected = true)
    }

    @Test
    fun `the plugin body accepts its own member helper`() {
        assertReceiverRule("setup(target)", selected = true)
    }

    @Test
    fun `this inside a lambda permits removal of inapplicable namesakes`() {
        assertReceiverRule("with(this) { this.setup(target) }", selected = true)
    }

    @Test
    fun `a constructed enclosing receiver does not block a unique helper`() {
        assertReceiverRule("with(ConventionPlugin()) { setup(target) }", selected = true)
    }

    @Test
    fun `a plugin label permits removal of inapplicable namesakes`() {
        assertReceiverRule("with(this@ConventionPlugin) { setup(target) }", selected = true)
    }

    @Test
    fun `an enclosing unread this label does not block a unique helper`() {
        assertReceiverRule("with(this@Missing) { setup(target) }", selected = true)
    }
}
