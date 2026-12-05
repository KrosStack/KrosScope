package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class ForeignReceiverRuleTest {
    @Test
    fun `a constructor property of a source type without a namesake permits the lexical helper`() {
        assertBindingSelection(
            """
                class Empty
                class ConventionPlugin(val receiver: Empty) : Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { with(receiver) { setup(target) } }
                }
            """.trimIndent(),
            selected = true,
        )
    }

    @Test
    fun `an unrelated opaque type does not affect a unique lambda helper`() {
        assertBindingSelection(
            """
                class Opaque : external.Base()
                class ConventionPlugin : Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { with(Opaque()) { setup(target) } }
                }
            """.trimIndent(),
            selected = true,
        )
    }

    @Test
    fun `inapplicable namesakes outside the receiver permit lambda inlining`() {
        assertReceiverRule("with(Empty()) { setup(target) }", selected = true)
    }

    @Test
    fun `a unique member of another class is not followed inside a lambda`() {
        assertBindingSelection(
            """
                class Foreign { fun setup(project: Project) { project.plugins.apply("java") } }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { with(Foreign()) { setup(target) } }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `binding removes an inapplicable source supertype namesake`() {
        assertReceiverRule("with(Foreign()) { setup(target) }", selected = true)
    }

    @Test
    fun `binding removes an inapplicable enclosing class namesake`() {
        assertReceiverRule("with(Holder.Nested()) { setup(target) }", selected = true)
    }

    @Test
    fun `a receiver property does not block a binding unique helper`() {
        assertReceiverRule("with(foreign) { setup(target) }", selected = true)
    }

    @Test
    fun `a receiver parameter does not block a binding unique helper`() {
        assertReceiverRule(
            "configure(target, Foreign())",
            selected = true,
            extra = """
            fun configure(project: Project, foreign: Foreign) { with(foreign) { setup(project) } }
            """.trimIndent(),
        )
    }

    @Test
    fun `constructed source receivers permit a binding unique helper`() {
        listOf("apply", "run").forEach { name ->
            assertReceiverRule("Foreign().$name { setup(target) }", selected = true)
        }
    }
}
