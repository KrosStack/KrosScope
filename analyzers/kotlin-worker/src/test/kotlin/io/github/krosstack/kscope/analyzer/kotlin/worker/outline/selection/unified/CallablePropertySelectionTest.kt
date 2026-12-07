package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class CallablePropertySelectionTest {
    @Test
    fun `callable properties in every owner compete in every call context`() {
        val owners = listOf(
            "class Other(val setup: (Project) -> Unit)",
            "class Other { val setup: (Project) -> Unit = external() }",
            "object Other { val setup: (Project) -> Unit = external() }",
            "open class Base { companion object { val setup: (Project) -> Unit = external() } }",
            "val setup: (Project) -> Unit = external()",
            "val String.setup: (Project) -> Unit get() = external()",
        )
        owners.forEach { declaration -> assertProperty(declaration) }
    }

    @Test
    fun `an unresolved declared property type cannot be removed`() {
        assertProperty("val setup: external.Action = external()")
    }

    @Test
    fun `an inferred property type cannot be assumed noncallable`() {
        assertProperty("val setup = external()")
    }

    @Test
    fun `a callable type alias participates in binding`() {
        assertProperty("typealias Action = (Project) -> Unit; val setup: Action = external()")
    }

    @Test
    fun `an inherited invoke operator participates in binding`() {
        assertProperty(
            """
                open class ActionBase { operator fun invoke(project: Project) {} }
                class Action : ActionBase()
                val setup: Action = Action()
            """.trimIndent(),
        )
    }

    @Test
    fun `a source class without invoke proves a property noncallable`() {
        assertProperty("class Action; val setup: Action = Action()", selected = true)
    }

    @Test
    fun `a visible extension invoke prevents assuming a declared scalar is noncallable`() {
        assertProperty("operator fun Int.invoke(project: Project) {}; val setup: Int = 0")
    }

    @Test
    fun `a local extension invoke prevents assuming a local scalar is noncallable`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) {
                        operator fun Int.invoke(project: Project) {}
                        val setup: Int = 0
                        setup(target)
                    }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a sole callable property is never followed`() {
        assertBindingSelection(
            """
                class ConventionPlugin(val setup: (Project) -> Unit) : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    private fun assertProperty(declaration: String, selected: Boolean = false) {
        listOf("setup(target)", "external { another { setup(target) } }").forEach { call ->
            assertBindingSelection(
                """
                    class ConventionPlugin : Plugin<Project> {
                        private fun setup(project: Project) { project.plugins.apply("java") }
                        override fun apply(target: Project) { $call }
                    }
                """.trimIndent(),
                selected,
                "Other.kt" to "package unrelated; $declaration",
            )
        }
    }
}
