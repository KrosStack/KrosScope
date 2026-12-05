package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class LambdaParameterContractTest {
    @Test
    fun `an unrelated callee extension does not prevent unique lambda helper selection`() {
        assertImplicitParameter("Unrelated", selected = true)
    }

    @Test
    fun `an equal source extension establishes the implicit parameter type`() {
        assertImplicitParameter("Project", selected = true)
    }

    private fun assertImplicitParameter(receiver: String, selected: Boolean) {
        assertBindingSelection(
            """
                class Unrelated
                class Empty
                fun $receiver.run(action: (Empty) -> Unit) {}
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { target.run { with(it) { setup(target) } } }
                }
            """.trimIndent(),
            selected,
        )
    }
}
