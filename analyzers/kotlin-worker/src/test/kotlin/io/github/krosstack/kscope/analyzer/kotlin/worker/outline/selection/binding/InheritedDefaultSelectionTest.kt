package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class InheritedDefaultSelectionTest {
    @Test
    fun `an override and a base with a default remain ambiguous`() {
        assertDefault("", "Base", "setup(target)")
    }

    @Test
    fun `an inherited default prevents falling through to a top level namesake`() {
        assertDefault(
            "fun setup(project: Project) { project.plugins.apply(\"application\") }",
            "Base",
            "setup(target)",
            selected = false,
        )
    }

    @Test
    fun `overrides through two inheritance levels remain ambiguous`() {
        assertDefault(
            "open class Middle : Base() { override fun setup(project: Project, marker: Int) {} }",
            "Middle",
            "setup(target)",
        )
    }

    @Test
    fun `named calls cannot select an override above a base default`() {
        assertDefault("", "Base", "setup(project = target)")
    }

    @Test
    fun `an imported object override competes with its base`() {
        val source = """
            import other.Helpers.setup
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        val helpers = """
            package other
            open class Base {
                open fun setup(project: Project, marker: Int = 0) { project.plugins.apply("application") }
            }
            object Helpers : Base() {
                override fun setup(project: Project, marker: Int) { project.plugins.apply("java") }
            }
        """.trimIndent()
        assertBindingSelection(source, false, "Helpers.kt" to helpers)
    }

    private fun assertDefault(extra: String, base: String, call: String, selected: Boolean = false) {
        val source = """
            open class Base {
                open fun setup(project: Project, marker: Int = 0) { project.plugins.apply("application") }
            }
            $extra
            class ConventionPlugin : $base(), Plugin<Project> {
                override fun setup(project: Project, marker: Int) { project.plugins.apply("java") }
                override fun apply(target: Project) { $call }
            }
        """.trimIndent()
        assertBindingSelection(source, selected)
    }
}
