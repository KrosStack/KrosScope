package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class CallableReachabilityTest {
    @Test
    fun `an inaccessible member invoke cannot make a property compete with a helper`() {
        assertInvoke("private operator fun invoke(project: Project) {}", selected = true)
    }

    @Test
    fun `an inaccessible inherited invoke cannot make a property compete with a helper`() {
        assertBindingSelection(
            plugin,
            true,
            "Other.kt" to """
                open class Base { private operator fun invoke(project: Project) {} }
                class Action : Base()
                val setup: Action = Action()
            """.trimIndent(),
        )
    }

    @Test
    fun `a reachable member invoke still makes a property compete with a helper`() {
        assertInvoke("operator fun invoke(project: Project) {}", selected = false)
    }

    @Test
    fun `a nullable alias to a callable class preserves the competing invoke`() {
        assertBindingSelection(
            plugin,
            false,
            "Other.kt" to """
                class Action { operator fun invoke(project: Project) {} }
                typealias NullableAction = Action?
                val setup: NullableAction = Action()
            """.trimIndent(),
        )
    }

    @Test
    fun `a nullable alias to a noncallable class leaves a unique helper`() {
        assertBindingSelection(
            plugin,
            true,
            "Other.kt" to """
                class Action
                typealias NullableAction = Action?
                val setup: NullableAction = Action()
            """.trimIndent(),
        )
    }

    private fun assertInvoke(declaration: String, selected: Boolean) {
        assertBindingSelection(
            plugin,
            selected,
            "Other.kt" to "class Action { $declaration }; val setup: Action = Action()",
        )
    }

    private companion object {
        val plugin = """
            class ConventionPlugin : Plugin<Project> {
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
    }
}
