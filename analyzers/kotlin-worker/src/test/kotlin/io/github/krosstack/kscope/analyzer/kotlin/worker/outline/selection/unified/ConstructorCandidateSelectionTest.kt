package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class ConstructorCandidateSelectionTest {
    @Test
    fun `constructors in every owner compete with a top level function in every context`() {
        listOf(
            "class setup(project: Project)",
            "class Other { class setup(project: Project) }",
            "object Other { class setup(project: Project) }",
        ).forEach { declaration ->
            listOf("setup(target)", "external { another { setup(target) } }").forEach { call ->
                assertConstructor(declaration, call, selected = false)
            }
        }
    }

    @Test
    fun `a sole constructor is recorded as unread`() {
        assertBindingSelection(
            """
                class setup(project: Project)
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a secondary constructor competes without an implicit primary constructor`() {
        assertConstructor("class setup { constructor(project: Project) }", "setup(target)", selected = false)
        assertConstructor("class setup { constructor(project: Project) }", "setup()", selected = true)
    }

    @Test
    fun `a primary constructor and a secondary constructor both participate in binding`() {
        val declaration = "class setup() { constructor(project: Project) : this() }"
        assertConstructor(declaration, "setup(target)", selected = false)
        assertConstructor(declaration, "setup()", selected = false)
    }

    @Test
    fun `a constructor with impossible arguments leaves a unique function available`() {
        assertConstructor("class setup", "setup(target)", selected = true)
        assertConstructor("class setup(other: Project)", "setup(project = target)", selected = true)
        assertConstructor("class setup<A, B>(project: Project)", "setup<Int>(target)", selected = true)
    }

    @Test
    fun `constructor defaults varargs and type arguments participate in binding`() {
        assertConstructor("class setup(project: Project? = null)", "setup()", selected = false)
        assertConstructor("class setup(vararg project: Project)", "setup(target)", selected = false)
        assertConstructor("class setup<T>(project: Project)", "setup<Int>(target)", selected = false)
    }

    private fun assertConstructor(declaration: String, call: String, selected: Boolean) {
        assertBindingSelection(
            """
                $declaration
                fun <T> setup(project: Project? = null) { project.plugins.apply("java") }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { $call }
                }
            """.trimIndent(),
            selected,
        )
    }
}
