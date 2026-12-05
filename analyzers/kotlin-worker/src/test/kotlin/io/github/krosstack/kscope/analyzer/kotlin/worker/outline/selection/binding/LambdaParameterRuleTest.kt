package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class LambdaParameterRuleTest {
    @Test
    fun `a dependency receiver preserves supported top level helper selection`() {
        assertTopLevel("with(target) { setup(target) }", selected = true)
    }

    @Test
    fun `an unknown lambda permits a unique top level helper`() {
        assertTopLevel("external { setup(target) }", selected = true)
    }

    @Test
    fun `binding excludes inapplicable namesakes inside dependency lambdas`() {
        assertReceiverRule("with(target) { setup(target) }", selected = true)
    }

    @Test
    fun `an unknown receiver permits a binding unique helper`() {
        assertReceiverRule("external { setup(target) }", selected = true)
    }

    @Test
    fun `an ordinary lambda permits removal of inapplicable namesakes`() {
        assertReceiverRule("visit { setup(target) }", selected = true, unread = listOf("visit"))
    }

    @Test
    fun `it permits a binding unique helper for every scope function name`() {
        listOf("with", "run", "apply", "external").forEach { name ->
            assertReceiverRule("val it = this; $name(target) { it.setup(target) }", selected = true)
        }
    }

    @Test
    fun `a member reached through it is not followed without its type`() {
        assertBindingSelection(
            """
                class Foreign { fun setup(project: Project) { project.plugins.apply("java") } }
                fun visit(action: (Foreign) -> Unit) {}
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { visit { it.setup(target) } }
                }
            """.trimIndent(),
            selected = false,
            unread = listOf("visit"),
        )
    }

    @Test
    fun `a declared lambda parameter type establishes a foreign helper as unread`() {
        assertBindingSelection(
            """
                class Foreign { fun setup(project: Project) { project.plugins.apply("java") } }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { external { value: Foreign -> value.setup(target) } }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a declared ordinary lambda accepts a stable plugin alias other than it`() {
        assertReceiverRule("val self = this; visit { self.setup(target) }", selected = true, unread = listOf("visit"))
    }

    @Test
    fun `ambiguous lambda signatures do not block a binding unique helper`() {
        assertReceiverRule("ambiguous { setup(target) }", selected = true, unread = listOf("ambiguous"))
    }

    private fun assertTopLevel(body: String, selected: Boolean) {
        assertBindingSelection(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { $body }
                }
            """.trimIndent(),
            selected,
        )
    }
}
